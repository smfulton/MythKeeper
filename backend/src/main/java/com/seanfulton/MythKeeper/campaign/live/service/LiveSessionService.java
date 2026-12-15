package com.seanfulton.MythKeeper.campaign.live.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMember;
import com.seanfulton.MythKeeper.campaign.entity.Visibility;
import com.seanfulton.MythKeeper.campaign.live.dto.LiveEvent;
import com.seanfulton.MythKeeper.campaign.live.dto.LiveMessageResponse;
import com.seanfulton.MythKeeper.campaign.live.dto.LiveSessionResponse;
import com.seanfulton.MythKeeper.campaign.live.dto.LiveStateResponse;
import com.seanfulton.MythKeeper.campaign.live.dto.StartLiveSessionRequest;
import com.seanfulton.MythKeeper.campaign.live.entity.LiveAudience;
import com.seanfulton.MythKeeper.campaign.live.entity.LiveMessage;
import com.seanfulton.MythKeeper.campaign.live.entity.LiveMessageKind;
import com.seanfulton.MythKeeper.campaign.live.entity.LiveSession;
import com.seanfulton.MythKeeper.campaign.live.repository.LiveMessageRepository;
import com.seanfulton.MythKeeper.campaign.live.repository.LiveSessionRepository;
import com.seanfulton.MythKeeper.campaign.repository.CampaignMemberRepository;
import com.seanfulton.MythKeeper.campaign.service.CampaignService.CampaignAccess;
import com.seanfulton.MythKeeper.campaign.session.entity.GameSession;
import com.seanfulton.MythKeeper.campaign.session.repository.GameSessionRepository;
import com.seanfulton.MythKeeper.common.exception.BadRequestException;
import com.seanfulton.MythKeeper.common.exception.ConflictException;
import com.seanfulton.MythKeeper.common.exception.ForbiddenException;
import com.seanfulton.MythKeeper.dice.DiceRoll;
import com.seanfulton.MythKeeper.dice.DiceRoller;
import com.seanfulton.MythKeeper.user.entity.User;

import lombok.RequiredArgsConstructor;

/**
 * The live session of a campaign: starting and ending it, the chat, dice and notes.
 * Callers pass the {@link CampaignAccess}, so membership is already checked.
 *
 * Who reads what:
 *   chat, /roll, /pubnote, system  → everyone (TABLE)
 *   /gmroll, /dmnote               → the owner, DMs and the author (GM)
 *   /note                          → the author only, never the DM (AUTHOR)
 * /pubnote is also added to the session log entry's summary and /dmnote to its GM notes.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class LiveSessionService {

    /** How many recent messages a member gets when opening the live view. */
    static final int HISTORY_SIZE = 200;

    /** Matches the session log form's limit, so the entry stays editable. */
    static final int MAX_SESSION_TEXT = 20_000;

    private final LiveSessionRepository sessionRepository;

    private final LiveMessageRepository messageRepository;

    private final GameSessionRepository gameSessionRepository;

    private final CampaignMemberRepository memberRepository;

    private final DiceRoller diceRoller;

    private final ApplicationEventPublisher events;

    public LiveStateResponse getState(CampaignAccess access, User user) {
        return sessionRepository.findByCampaignAndEndedAtIsNull(access.campaign())
                .map(session -> {
                    List<LiveMessageResponse> messages = messageRepository.findVisible(
                                    session, user, access.isOwnerOrDm(), LiveAudience.TABLE, LiveAudience.GM,
                                    PageRequest.of(0, HISTORY_SIZE))
                            .reversed()
                            .stream()
                            .map(LiveSessionService::toResponse)
                            .toList();
                    return new LiveStateResponse(toResponse(session), messages);
                })
                .orElse(new LiveStateResponse(null, List.of()));
    }

    @Transactional
    public LiveStateResponse start(StartLiveSessionRequest request, CampaignAccess access, User user) {
        access.requireOwnerOrDm();
        Campaign campaign = access.campaign();
        if (sessionRepository.findByCampaignAndEndedAtIsNull(campaign).isPresent()) {
            throw new ConflictException("A live session is already running in this campaign");
        }

        GameSession gameSession = request.gameSessionId() != null
                ? gameSessionRepository.findByIdAndCampaign(request.gameSessionId(), campaign)
                        .orElseThrow(() -> new BadRequestException("Session not found in this campaign: " + request.gameSessionId()))
                : newGameSession(campaign, request.title(), user);
        if (gameSession.getVisibility() == Visibility.GM_ONLY) {
            // Players would see its title, and /pubnote writes into its summary.
            throw new BadRequestException("Make this session public before playing it live");
        }

        LiveSession session = new LiveSession();
        session.setCampaign(campaign);
        session.setGameSession(gameSession);
        session.setStartedBy(user);
        session = sessionRepository.save(session);

        LiveSessionResponse response = toResponse(session);
        publish(LiveDelivery.toTable(new LiveEvent(LiveEvent.Type.STARTED, campaign.getId(), response, null)));
        LiveMessage started = system(session, name(user) + " started the live session.");

        return new LiveStateResponse(response, List.of(toResponse(started)));
    }

    @Transactional
    public void end(CampaignAccess access, User user) {
        access.requireOwnerOrDm();
        LiveSession session = requireRunning(access.campaign());

        system(session, name(user) + " ended the live session.");
        session.setEndedAt(LocalDateTime.now());
        sessionRepository.save(session);

        publish(LiveDelivery.toTable(new LiveEvent(LiveEvent.Type.ENDED, access.campaign().getId(), toResponse(session), null)));
    }

    /** A chat line, or one of the commands. Returns the stored message. */
    @Transactional
    public LiveMessageResponse post(String rawText, CampaignAccess access, User user) {
        LiveSession session = requireRunning(access.campaign());
        String text = rawText == null ? "" : rawText.strip();
        if (text.isEmpty()) {
            throw new BadRequestException("Message is empty");
        }

        LiveMessage message = new LiveMessage();
        message.setLiveSession(session);
        message.setAuthor(user);

        if (!text.startsWith("/")) {
            message.setKind(LiveMessageKind.CHAT);
            message.setAudience(LiveAudience.TABLE);
            message.setText(text);
        } else {
            String[] parts = text.split("\\s+", 2);
            String command = parts[0].toLowerCase(Locale.ROOT);
            String rest = parts.length > 1 ? parts[1].strip() : "";

            switch (command) {
                case "/roll", "/r" -> roll(message, rest, LiveAudience.TABLE);
                case "/gmroll", "/gr" -> roll(message, rest, LiveAudience.GM);
                case "/note" -> note(message, rest, LiveMessageKind.PRIVATE_NOTE, LiveAudience.AUTHOR);
                case "/pubnote" -> {
                    note(message, rest, LiveMessageKind.PUBLIC_NOTE, LiveAudience.TABLE);
                    GameSession log = session.getGameSession();
                    log.setSummary(append(log.getSummary(), name(user) + ": " + rest, "session summary"));
                }
                case "/dmnote" -> {
                    if (!access.isOwnerOrDm()) {
                        throw new ForbiddenException("Only the GM can write DM notes. Use /note for a private note.");
                    }
                    note(message, rest, LiveMessageKind.DM_NOTE, LiveAudience.GM);
                    GameSession log = session.getGameSession();
                    log.setGmNotes(append(log.getGmNotes(), rest, "session GM notes"));
                }
                default -> throw new BadRequestException(
                        "Unknown command " + command + ". Type /help to see the commands.");
            }
        }

        message = messageRepository.save(message);
        deliver(message, access.campaign());
        return toResponse(message);
    }

    private void roll(LiveMessage message, String rest, LiveAudience audience) {
        DiceRoller.Command command = DiceRoller.parseCommand(rest);
        DiceRoll roll = diceRoller.roll(command.expression());
        message.setKind(LiveMessageKind.ROLL);
        message.setAudience(audience);
        message.setText(command.label());
        message.setRollExpression(roll.expression());
        message.setRollTotal(roll.total());
        message.setRollBreakdown(roll.breakdown());
    }

    private static void note(LiveMessage message, String rest, LiveMessageKind kind, LiveAudience audience) {
        if (rest.isEmpty()) {
            throw new BadRequestException("Write the note after the command, e.g. /note The innkeeper is lying");
        }
        message.setKind(kind);
        message.setAudience(audience);
        message.setText(rest);
    }

    /** Adds a line to a session log text, keeping it within the form's limit. */
    private static String append(String existing, String line, String what) {
        String result = existing == null || existing.isBlank() ? line : existing.stripTrailing() + "\n" + line;
        if (result.length() > MAX_SESSION_TEXT) {
            throw new BadRequestException("The " + what + " is full (" + MAX_SESSION_TEXT + " characters)");
        }
        return result;
    }

    private GameSession newGameSession(Campaign campaign, String title, User user) {
        int number = gameSessionRepository.findMaxSessionNumber(campaign) + 1;
        GameSession gameSession = new GameSession();
        gameSession.setCampaign(campaign);
        gameSession.setSessionNumber(number);
        gameSession.setTitle(title == null || title.isBlank() ? "Session " + number : title.strip());
        gameSession.setPlayedOn(LocalDate.now());
        gameSession.setVisibility(Visibility.PUBLIC);
        gameSession.setCreatedBy(user);
        return gameSessionRepository.save(gameSession);
    }

    private LiveSession requireRunning(Campaign campaign) {
        return sessionRepository.findByCampaignAndEndedAtIsNull(campaign)
                .orElseThrow(() -> new ConflictException("No live session is running in this campaign"));
    }

    private LiveMessage system(LiveSession session, String text) {
        LiveMessage message = new LiveMessage();
        message.setLiveSession(session);
        message.setKind(LiveMessageKind.SYSTEM);
        message.setAudience(LiveAudience.TABLE);
        message.setText(text);
        message = messageRepository.save(message);
        deliver(message, session.getCampaign());
        return message;
    }

    /** Sends the message to exactly the people allowed to read it. */
    private void deliver(LiveMessage message, Campaign campaign) {
        LiveEvent event = new LiveEvent(LiveEvent.Type.MESSAGE, campaign.getId(), null, toResponse(message));
        switch (message.getAudience()) {
            case TABLE -> publish(LiveDelivery.toTable(event));
            case AUTHOR -> publish(LiveDelivery.toUsers(event, Set.of(message.getAuthor().getUsername())));
            case GM -> {
                Set<String> readers = new HashSet<>();
                for (CampaignMember member : memberRepository.findByCampaignOrderByJoinedAtAsc(campaign)) {
                    if (Visibility.isGameMaster(member.getRole())) {
                        readers.add(member.getUser().getUsername());
                    }
                }
                if (message.getAuthor() != null) {
                    readers.add(message.getAuthor().getUsername());
                }
                publish(LiveDelivery.toUsers(event, readers));
            }
        }
    }

    private void publish(LiveDelivery delivery) {
        events.publishEvent(delivery);
    }

    private static String name(User user) {
        return user.getDisplayName() != null ? user.getDisplayName() : user.getUsername();
    }

    static LiveSessionResponse toResponse(LiveSession session) {
        GameSession log = session.getGameSession();
        User startedBy = session.getStartedBy();
        return new LiveSessionResponse(
                session.getId(),
                session.getCampaign().getId(),
                log.getId(),
                log.getSessionNumber(),
                log.getTitle(),
                startedBy == null ? null : name(startedBy),
                session.getStartedAt(),
                session.getEndedAt()
        );
    }

    static LiveMessageResponse toResponse(LiveMessage message) {
        User author = message.getAuthor();
        return new LiveMessageResponse(
                message.getId(),
                message.getLiveSession().getId(),
                message.getKind(),
                message.getAudience(),
                author == null ? null : author.getUsername(),
                author == null ? null : name(author),
                message.getText(),
                message.getRollExpression(),
                message.getRollTotal(),
                message.getRollBreakdown(),
                message.getCreatedAt()
        );
    }
}
