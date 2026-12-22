package com.seanfulton.MythKeeper.campaign.live.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.seanfulton.MythKeeper.campaign.character.entity.PlayerCharacter;
import com.seanfulton.MythKeeper.campaign.character.repository.PlayerCharacterRepository;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMember;
import com.seanfulton.MythKeeper.campaign.entity.Visibility;
import com.seanfulton.MythKeeper.campaign.event.ChatMessagePostedEvent;
import com.seanfulton.MythKeeper.campaign.event.TurnChangedEvent;
import com.seanfulton.MythKeeper.campaign.live.dto.LiveMapResponse;
import com.seanfulton.MythKeeper.campaign.map.entity.CampaignMap;
import com.seanfulton.MythKeeper.campaign.map.fog.MapFog;
import com.seanfulton.MythKeeper.campaign.map.repository.CampaignMapRepository;
import com.seanfulton.MythKeeper.campaign.live.dto.LiveEvent;
import com.seanfulton.MythKeeper.campaign.live.dto.LiveMessageResponse;
import com.seanfulton.MythKeeper.campaign.live.dto.LiveSessionResponse;
import com.seanfulton.MythKeeper.campaign.live.dto.LiveStateResponse;
import com.seanfulton.MythKeeper.campaign.live.dto.RollDetail;
import com.seanfulton.MythKeeper.campaign.live.dto.SessionChatResponse;
import com.seanfulton.MythKeeper.campaign.live.dto.SessionRecapResponse;
import com.seanfulton.MythKeeper.campaign.live.dto.SpeakAs;
import com.seanfulton.MythKeeper.campaign.live.dto.SpeakerOption;
import com.seanfulton.MythKeeper.campaign.live.dto.StartLiveSessionRequest;
import com.seanfulton.MythKeeper.campaign.live.entity.LiveAudience;
import com.seanfulton.MythKeeper.campaign.live.entity.LiveMessage;
import com.seanfulton.MythKeeper.campaign.live.entity.LiveMessageKind;
import com.seanfulton.MythKeeper.campaign.live.entity.LiveSession;
import com.seanfulton.MythKeeper.campaign.live.entity.SpeakerKind;
import com.seanfulton.MythKeeper.campaign.live.repository.LiveMessageRepository;
import com.seanfulton.MythKeeper.campaign.live.repository.LiveSessionRepository;
import com.seanfulton.MythKeeper.campaign.map.dto.MapGrid;
import com.seanfulton.MythKeeper.campaign.safety.service.XCardService;
import com.seanfulton.MythKeeper.campaign.npc.entity.Npc;
import com.seanfulton.MythKeeper.campaign.npc.repository.NpcRepository;
import com.seanfulton.MythKeeper.campaign.repository.CampaignMemberRepository;
import com.seanfulton.MythKeeper.campaign.service.CampaignService.CampaignAccess;
import com.seanfulton.MythKeeper.campaign.session.dto.GameSessionRequest;
import com.seanfulton.MythKeeper.campaign.session.entity.GameSession;
import com.seanfulton.MythKeeper.campaign.session.repository.GameSessionRepository;
import com.seanfulton.MythKeeper.common.exception.BadRequestException;
import com.seanfulton.MythKeeper.common.exception.ConflictException;
import com.seanfulton.MythKeeper.common.exception.ForbiddenException;
import com.seanfulton.MythKeeper.common.exception.NotFoundException;
import com.seanfulton.MythKeeper.dice.DiceRoll;
import com.seanfulton.MythKeeper.dice.DiceRoller;
import com.seanfulton.MythKeeper.common.ratelimit.Limit;
import com.seanfulton.MythKeeper.common.ratelimit.RateLimits;
import com.seanfulton.MythKeeper.user.dto.DiceSkin;
import com.seanfulton.MythKeeper.user.entity.User;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import lombok.RequiredArgsConstructor;
import tools.jackson.databind.json.JsonMapper;

/**
 * The live session of a campaign: starting and ending it, the chat, dice and notes.
 * Callers pass the {@link CampaignAccess}, so membership is already checked.
 *
 * Who reads what:
 *   chat, /me, /roll, /pubnote, system → everyone (TABLE)
 *   /gmroll, /dmnote, /w gm             → the owner, DMs and the author (GM)
 *   /selfroll, /note                    → the author only, never the DM (AUTHOR)
 *   /w name                             → the author and that member only (WHISPER)
 * /pubnote is also added to the session log entry's summary and /dmnote to its GM notes.
 * Chat, emotes, whispers and rolls can be posted as one of your characters or (GM) an NPC.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class LiveSessionService {

    /** How many recent messages a member gets when opening the live view. */
    static final int HISTORY_SIZE = 200;

    /** How many messages one page of a session log entry's chat holds. */
    static final int LOG_PAGE_SIZE = 100;

    /** Matches the session log form's limit, so the entry stays editable. */
    static final int MAX_SESSION_TEXT = GameSessionRequest.MAX_TEXT;

    private final LiveSessionRepository sessionRepository;

    private final LiveMessageRepository messageRepository;

    private final GameSessionRepository gameSessionRepository;

    private final CampaignMemberRepository memberRepository;

    private final PlayerCharacterRepository characterRepository;

    private final NpcRepository npcRepository;

    private final CampaignMapRepository mapRepository;

    private final DiceRoller diceRoller;

    private final JsonMapper jsonMapper;

    private final ApplicationEventPublisher events;

    private final EntityManager entityManager;

    private final XCardService xCardService;

    private final RateLimits limits;

    public LiveStateResponse getState(CampaignAccess access, User user) {
        return sessionRepository.findByCampaignAndEndedAtIsNull(access.campaign())
                .map(session -> {
                    List<LiveMessageResponse> messages = messageRepository.findVisible(
                                    session, user, access.isOwnerOrDm(), LiveAudience.TABLE, LiveAudience.GM,
                                    PageRequest.of(0, HISTORY_SIZE))
                            .reversed()
                            .stream()
                            .map(this::toResponse)
                            .toList();
                    return new LiveStateResponse(toResponse(session), messages, xCardService.openTap(access).orElse(null));
                })
                .orElse(new LiveStateResponse(null, List.of(), null));
    }

    /**
     * The chat, rolls and notes played under a session log entry, as far as the user may read
     * them, newest page first. A GM-only entry reads as missing to players, like the entry itself.
     */
    public SessionChatResponse getSessionChat(Long gameSessionId, Long beforeMessageId, CampaignAccess access, User user) {
        GameSession log = gameSessionRepository.findByIdAndCampaign(gameSessionId, access.campaign())
                .filter(entry -> entry.getVisibility().isVisibleTo(access.role()))
                .orElseThrow(() -> new NotFoundException("Session not found"));

        // One more than a page, to know whether there is an older one.
        List<LiveMessage> newest = messageRepository.findVisibleInLog(
                log, beforeMessageId == null ? Long.MAX_VALUE : beforeMessageId,
                user, access.isOwnerOrDm(), LiveAudience.TABLE, LiveAudience.GM, PageRequest.of(0, LOG_PAGE_SIZE + 1));
        boolean hasMore = newest.size() > LOG_PAGE_SIZE;

        return new SessionChatResponse(
                sessionRepository.findByGameSessionOrderByIdAsc(log).stream()
                        .map(part -> new SessionChatResponse.LiveSessionPart(
                                part.getPublicId(),
                                part.getStartedBy() == null ? null : name(part.getStartedBy()),
                                part.getStartedAt(),
                                part.getEndedAt()))
                        .toList(),
                newest.subList(0, hasMore ? LOG_PAGE_SIZE : newest.size())
                        .reversed()
                        .stream()
                        .map(this::toResponse)
                        .toList(),
                hasMore);
    }

    /**
     * A draft of the entry's summary from its public notes: a sentence for each note, a paragraph for
     * each live session. Nothing is saved.
     */
    public SessionRecapResponse draftRecap(Long gameSessionId, CampaignAccess access) {
        access.requireOwnerOrDm();
        GameSession log = gameSessionRepository.findByIdAndCampaign(gameSessionId, access.campaign())
                .orElseThrow(() -> new NotFoundException("Session not found"));

        List<LiveMessage> notes = messageRepository.findInLog(log, LiveMessageKind.PUBLIC_NOTE, LiveAudience.TABLE);
        Map<Long, List<String>> paragraphs = new LinkedHashMap<>();
        for (LiveMessage note : notes) {
            paragraphs.computeIfAbsent(note.getLiveSession().getId(), id -> new ArrayList<>()).add(sentence(plainText(note)));
        }
        String draft = paragraphs.values().stream()
                .map(sentences -> String.join(" ", sentences))
                .collect(Collectors.joining("\n\n"));
        return new SessionRecapResponse(draft, notes.size(), log.getSummary());
    }

    /** The message's text with the results of its inline rolls. */
    private String plainText(LiveMessage message) {
        return message.getRollDetail() == null ? message.getText()
                : DiceRoller.withResults(message.getText(), jsonMapper.readValue(message.getRollDetail(), RollDetail.class).rolls());
    }

    /** "met the innkeeper" becomes "Met the innkeeper." */
    private static String sentence(String text) {
        String line = text.strip();
        int first = line.offsetByCodePoints(0, 1);
        String result = line.substring(0, first).toUpperCase(Locale.ROOT) + line.substring(first);
        return result.matches("(?s).*[.!?\u2026][\"')\u201d\u2019]*") ? result : result + ".";
    }

    /** Who the user may post as: themself, their characters here, and (GM) every NPC. */
    public List<SpeakerOption> getSpeakers(CampaignAccess access, User user) {
        List<SpeakerOption> options = new ArrayList<>();
        options.add(new SpeakerOption(SpeakerKind.USER, null, name(user)));
        for (PlayerCharacter character : characterRepository.findByCampaignOrderByNameAsc(access.campaign())) {
            if (character.getOwner() != null && character.getOwner().getId().equals(user.getId())) {
                options.add(new SpeakerOption(SpeakerKind.CHARACTER, character.getPublicId(), character.getName()));
            }
        }
        if (access.isOwnerOrDm()) {
            for (Npc npc : npcRepository.findByCampaignOrderByNameAsc(access.campaign())) {
                options.add(new SpeakerOption(SpeakerKind.NPC, npc.getPublicId(), npc.getName()));
            }
        }
        return options;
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
                        .orElseThrow(() -> new BadRequestException("Session not found in this campaign"))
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
        publish(LiveDelivery.toTable(new LiveEvent(LiveEvent.Type.STARTED, campaign.getPublicId(), response, null)));
        LiveMessage started = system(session, name(user) + " started the live session.");

        return new LiveStateResponse(response, List.of(toResponse(started)), null);
    }

    @Transactional
    public void end(CampaignAccess access, User user) {
        access.requireOwnerOrDm();
        LiveSession session = requireRunning(access.campaign());

        system(session, name(user) + " ended the live session.");
        session.setEndedAt(LocalDateTime.now());
        sessionRepository.save(session);

        publish(LiveDelivery.toTable(new LiveEvent(LiveEvent.Type.ENDED, access.campaign().getPublicId(), toResponse(session), null)));
        turnSeenOn(session.getActiveMap());
    }

    /**
     * Shows a map to the table (or, with null, puts it away). Only the GM; the GM can preview
     * other maps in their own page without moving the players.
     */
    @Transactional
    public LiveSessionResponse showMap(Long mapId, CampaignAccess access, User user) {
        access.requireOwnerOrDm();
        Campaign campaign = access.campaign();
        LiveSession session = requireRunning(campaign);

        CampaignMap map = mapId == null ? null : mapRepository.findByIdAndCampaign(mapId, campaign)
                .orElseThrow(() -> new BadRequestException("Map not found in this campaign"));
        CampaignMap current = session.getActiveMap();
        if (map == null ? current == null : current != null && current.getId().equals(map.getId())) {
            return toResponse(session); // already showing it: no event, no chat line
        }

        session.setActiveMap(map);
        sessionRepository.save(session);
        system(session, map == null
                ? name(user) + " put the map away."
                : name(user) + " showed the map " + map.getName() + ".");
        LiveSessionResponse response = toResponse(session);
        publish(LiveDelivery.toTable(new LiveEvent(LiveEvent.Type.MAP_CHANGED, campaign.getPublicId(), response, null)));
        turnSeenOn(map == null ? current : map);
        return response;
    }

    /** A combat may be running there: whose turn it is shows only while the table sees the map. */
    private void turnSeenOn(CampaignMap map) {
        if (map != null && map.getCombatRound() > 0) {
            events.publishEvent(new TurnChangedEvent(map.getCampaign().getId(), map.getId()));
        }
    }

    /** True when the map is shown in the campaign's running live session (players may then see it). */
    public boolean isShownToTable(Campaign campaign, Long mapId) {
        return sessionRepository.findByCampaignAndEndedAtIsNull(campaign)
                .map(LiveSession::getActiveMap)
                .map(map -> map.getId().equals(mapId))
                .orElse(false);
    }

    /**
     * Called before a map is deleted: if the table is looking at it, take it down first so
     * everyone's page clears (the database would only null the column).
     */
    @Transactional
    public void mapDeleted(CampaignMap map, User user) {
        sessionRepository.findByCampaignAndEndedAtIsNull(map.getCampaign())
                .filter(session -> session.getActiveMap() != null && session.getActiveMap().getId().equals(map.getId()))
                .ifPresent(session -> {
                    session.setActiveMap(null);
                    sessionRepository.save(session);
                    system(session, name(user) + " deleted the map " + map.getName() + ".");
                    publish(LiveDelivery.toTable(new LiveEvent(LiveEvent.Type.MAP_CHANGED,
                            map.getCampaign().getPublicId(), toResponse(session), null)));
                });
    }

    /** Called after a map's fog of war changed: everyone looking at it draws it again, or only the GMs if it isn't shown. */
    @Transactional
    public void fogChanged(CampaignMap map, MapFog fog) {
        Campaign campaign = map.getCampaign();
        LiveEvent event = LiveEvent.fog(campaign.getPublicId(), map.getPublicId(), fog);
        publish(isShownToTable(campaign, map.getId())
                ? LiveDelivery.toTable(event)
                : LiveDelivery.toUsers(event, memberRepository.findByCampaignOrderByJoinedAtAsc(campaign).stream()
                        .filter(member -> Visibility.isGameMaster(member.getRole()))
                        .map(member -> member.getUser().getUsername())
                        .collect(Collectors.toSet())));
    }

    /** Called after a map's grid changed: if the table is looking at it, every page redraws it. */
    @Transactional
    public void mapChanged(CampaignMap map) {
        sessionRepository.findByCampaignAndEndedAtIsNull(map.getCampaign())
                .filter(session -> session.getActiveMap() != null && session.getActiveMap().getId().equals(map.getId()))
                .ifPresent(session -> publish(LiveDelivery.toTable(new LiveEvent(LiveEvent.Type.MAP_CHANGED,
                        map.getCampaign().getPublicId(), toResponse(session), null))));
    }

    /** Posts a system line to the table if a live session is running; otherwise does nothing. */
    @Transactional
    public void announce(Campaign campaign, String text) {
        sessionRepository.findByCampaignAndEndedAtIsNull(campaign).ifPresent(session -> system(session, text));
    }

    /** A chat line without speaking as anyone. */
    @Transactional
    public LiveMessageResponse post(String rawText, CampaignAccess access, User user) {
        return post(rawText, null, access, user);
    }

    /** A chat line, or one of the commands. Returns the stored message. */
    @Transactional
    public LiveMessageResponse post(String rawText, SpeakAs speakAs, CampaignAccess access, User user) {
        LiveSession session = requireRunning(access.campaign());
        String text = rawText == null ? "" : rawText.strip();
        if (text.isEmpty()) {
            throw new BadRequestException("Message is empty");
        }

        LiveMessage message = new LiveMessage();
        message.setLiveSession(session);
        message.setAuthor(user);
        boolean canSpeakAs = true;

        if (!text.startsWith("/")) {
            chat(message, text, LiveMessageKind.CHAT, LiveAudience.TABLE);
        } else {
            String[] parts = text.split("\\s+", 2);
            String command = parts[0].toLowerCase(Locale.ROOT);
            String rest = parts.length > 1 ? parts[1].strip() : "";

            switch (command) {
                case "/roll", "/r" -> roll(message, rest, LiveAudience.TABLE);
                case "/gmroll", "/gr" -> roll(message, rest, LiveAudience.GM);
                case "/selfroll", "/sr" -> roll(message, rest, LiveAudience.AUTHOR);
                case "/me", "/emote" -> {
                    if (rest.isEmpty()) {
                        throw new BadRequestException("Write the action after /me, e.g. /me draws a sword");
                    }
                    chat(message, rest, LiveMessageKind.EMOTE, LiveAudience.TABLE);
                }
                case "/w", "/whisper" -> whisper(message, rest, access, user);
                case "/note" -> {
                    note(message, rest, LiveMessageKind.PRIVATE_NOTE, LiveAudience.AUTHOR);
                    canSpeakAs = false;
                }
                case "/pubnote" -> {
                    String noted = note(message, rest, LiveMessageKind.PUBLIC_NOTE, LiveAudience.TABLE);
                    GameSession log = lockedLog(session);
                    log.setSummary(append(log.getSummary(), name(user) + ": " + noted, "session summary"));
                    canSpeakAs = false;
                }
                case "/dmnote" -> {
                    if (!access.isOwnerOrDm()) {
                        throw new ForbiddenException("Only the GM can write DM notes. Use /note for a private note.");
                    }
                    String noted = note(message, rest, LiveMessageKind.DM_NOTE, LiveAudience.GM);
                    GameSession log = lockedLog(session);
                    log.setGmNotes(append(log.getGmNotes(), noted, "session GM notes"));
                    canSpeakAs = false;
                }
                default -> throw new BadRequestException(
                        "Unknown command " + command + ". Type /help to see the commands.");
            }
        }

        if (canSpeakAs) {
            applySpeakAs(message, speakAs, access, user);
        }

        message = messageRepository.save(message);
        deliver(message, access.campaign());
        if (message.getAudience() == LiveAudience.WHISPER || (message.getText() != null && message.getText().indexOf('@') >= 0)) {
            limits.require(Limit.NOTIFY, "user:" + user.getUsername());
            events.publishEvent(new ChatMessagePostedEvent(message.getId()));
        }
        return toResponse(message);
    }

    /**
     * A roll from a character's sheet, posted as that character. The caller has checked that the user
     * may roll for it and worked out the dice from the saved sheet.
     */
    @Transactional
    public LiveMessageResponse rollFor(
            PlayerCharacter character, String label, DiceRoll roll, LiveAudience audience, CampaignAccess access, User user) {
        LiveMessage message = new LiveMessage();
        message.setLiveSession(requireRunning(access.campaign()));
        message.setAuthor(user);
        message.setKind(LiveMessageKind.ROLL);
        message.setAudience(audience);
        message.setText(label);
        message.setSpeakerName(character.getName());
        message.setSpeakerKind(SpeakerKind.CHARACTER);
        setRolls(message, List.of(roll));

        message = messageRepository.save(message);
        deliver(message, access.campaign());
        return toResponse(message);
    }

    /** Chat, an emote or a note; [[...]] inside is rolled, in order. Returns the rolls. */
    private List<DiceRoll> chat(LiveMessage message, String text, LiveMessageKind kind, LiveAudience audience) {
        message.setKind(kind);
        message.setAudience(audience);
        message.setText(text);
        List<String> inline = DiceRoller.inlineExpressions(text);
        if (inline.isEmpty()) {
            return List.of();
        }
        List<DiceRoll> rolls = diceRoller.rollAll(inline);
        setRolls(message, rolls);
        return rolls;
    }

    /** The command's rolls, then any [[...]] in its label. "/roll [[1d20]]" means "/roll 1d20". */
    private void roll(LiveMessage message, String rest, LiveAudience audience) {
        DiceRoller.Command command = DiceRoller.parseCommand(rest.replaceFirst("^\\[\\[(.*?)]]", "$1 "));
        List<String> expressions = new ArrayList<>(command.expressions());
        expressions.addAll(DiceRoller.inlineExpressions(command.label()));
        if (expressions.size() > DiceRoller.MAX_ROLLS) {
            throw new BadRequestException("Roll between 1 and " + DiceRoller.MAX_ROLLS + " times per command");
        }
        List<DiceRoll> rolls = diceRoller.rollAll(expressions);
        message.setKind(LiveMessageKind.ROLL);
        message.setAudience(audience);
        message.setText(command.label());
        setRolls(message, rolls);
    }

    /** Stores the rolls as JSON, plus plain-text columns that older pages and search can read. */
    private void setRolls(LiveMessage message, List<DiceRoll> rolls) {
        message.setRollDetail(jsonMapper.writeValueAsString(new RollDetail(rolls)));
        message.setRollExpression(rolls.stream().map(DiceRoll::expression).collect(Collectors.joining(" · ")));
        message.setRollBreakdown(rolls.stream().map(roll -> roll.breakdown() + " = " + roll.total())
                .collect(Collectors.joining(" · ")));
        message.setRollTotal(rolls.size() == 1 ? rolls.getFirst().total() : null);
    }

    /**
     * /w name message, or /w "Two Words" message. The name is a member's username or display
     * name (or its first word), or the name of a character they play. "/w gm" goes to the GMs.
     */
    private void whisper(LiveMessage message, String rest, CampaignAccess access, User user) {
        String name;
        String body;
        if (rest.startsWith("\"")) {
            int close = rest.indexOf('"', 1);
            if (close < 0) {
                throw new BadRequestException("Close the quotes around the name, e.g. /w \"Wren the Bold\" hello");
            }
            name = rest.substring(1, close).strip();
            body = rest.substring(close + 1).strip();
        } else {
            String[] parts = rest.split("\\s+", 2);
            name = parts[0];
            body = parts.length > 1 ? parts[1].strip() : "";
        }
        if (name.isEmpty() || body.isEmpty()) {
            throw new BadRequestException("Whisper like this: /w Pip meet me outside");
        }

        if (name.equalsIgnoreCase("gm") || name.equalsIgnoreCase("dm")) {
            chat(message, body, LiveMessageKind.CHAT, LiveAudience.GM);
            return;
        }

        User recipient = findMember(name, access.campaign());
        if (recipient.getId().equals(user.getId())) {
            throw new BadRequestException("You can't whisper to yourself. Use /note for a private note.");
        }
        chat(message, body, LiveMessageKind.CHAT, LiveAudience.WHISPER);
        message.setRecipient(recipient);
    }

    /** Finds one member by name: exact names first, then first words of names. */
    private User findMember(String name, Campaign campaign) {
        Map<Long, User> members = memberRepository.findByCampaignOrderByJoinedAtAsc(campaign).stream()
                .map(CampaignMember::getUser)
                .collect(Collectors.toMap(User::getId, Function.identity(), (a, b) -> a, LinkedHashMap::new));
        List<PlayerCharacter> characters = characterRepository.findByCampaignOrderByNameAsc(campaign).stream()
                .filter(character -> character.getOwner() != null && members.containsKey(character.getOwner().getId()))
                .toList();

        String wanted = name.toLowerCase(Locale.ROOT);
        Set<User> exact = new LinkedHashSet<>();
        Set<User> firstWord = new LinkedHashSet<>();
        for (User member : members.values()) {
            match(member, wanted, exact, firstWord, member.getUsername(), name(member));
        }
        for (PlayerCharacter character : characters) {
            match(members.get(character.getOwner().getId()), wanted, exact, firstWord, character.getName());
        }

        Set<User> found = exact.isEmpty() ? firstWord : exact;
        if (found.isEmpty()) {
            throw new BadRequestException("No one called \"" + name + "\" is in this campaign");
        }
        if (found.size() > 1) {
            throw new BadRequestException("\"" + name + "\" could mean " + found.stream().map(LiveSessionService::name)
                    .collect(Collectors.joining(" or ")) + ". Use their username.");
        }
        return found.iterator().next();
    }

    private static void match(User member, String wanted, Set<User> exact, Set<User> firstWord, String... names) {
        for (String candidate : names) {
            if (candidate == null) {
                continue;
            }
            String lower = candidate.toLowerCase(Locale.ROOT);
            if (lower.equals(wanted)) {
                exact.add(member);
            } else if (lower.split("\\s+")[0].equals(wanted)) {
                firstWord.add(member);
            }
        }
    }

    /** Players may speak as their own characters; GMs also as any NPC of the campaign. */
    private void applySpeakAs(LiveMessage message, SpeakAs speakAs, CampaignAccess access, User user) {
        if (speakAs == null || speakAs.kind() == null || speakAs.kind() == SpeakerKind.USER) {
            return;
        }
        if (speakAs.id() == null) {
            throw new BadRequestException("Choose who to speak as");
        }
        switch (speakAs.kind()) {
            case CHARACTER -> {
                PlayerCharacter character = characterRepository.findByPublicIdAndCampaign(speakAs.id(), access.campaign())
                        .orElseThrow(() -> new BadRequestException("Character not found in this campaign"));
                if (character.getOwner() == null || !character.getOwner().getId().equals(user.getId())) {
                    throw new ForbiddenException("You can only speak as your own characters");
                }
                message.setSpeakerName(character.getName());
                message.setSpeakerKind(SpeakerKind.CHARACTER);
            }
            case NPC -> {
                if (!access.isOwnerOrDm()) {
                    throw new ForbiddenException("Only the GM can speak as an NPC");
                }
                Npc npc = npcRepository.findByPublicIdAndCampaign(speakAs.id(), access.campaign())
                        .orElseThrow(() -> new BadRequestException("NPC not found in this campaign"));
                message.setSpeakerName(npc.getName());
                message.setSpeakerKind(SpeakerKind.NPC);
            }
            default -> { }
        }
    }

    /** A note. Returns its text with the results of its inline rolls, for the session log. */
    private String note(LiveMessage message, String rest, LiveMessageKind kind, LiveAudience audience) {
        if (rest.isEmpty()) {
            throw new BadRequestException("Write the note after the command, e.g. /note The innkeeper is lying");
        }
        return DiceRoller.withResults(rest, chat(message, rest, kind, audience));
    }

    /** The log entry as it is now, locked, so notes sent at the same moment don't replace each other. */
    private GameSession lockedLog(LiveSession session) {
        GameSession log = session.getGameSession();
        entityManager.refresh(log, LockModeType.PESSIMISTIC_WRITE);
        return log;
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

    public boolean isRunning(Campaign campaign) {
        return sessionRepository.findByCampaignAndEndedAtIsNull(campaign).isPresent();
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
        LiveEvent event = new LiveEvent(LiveEvent.Type.MESSAGE, campaign.getPublicId(), null, toResponse(message));
        switch (message.getAudience()) {
            case TABLE -> publish(LiveDelivery.toTable(event));
            case AUTHOR -> publish(LiveDelivery.toUsers(event, Set.of(message.getAuthor().getUsername())));
            case WHISPER -> publish(LiveDelivery.toUsers(event,
                    Set.of(message.getAuthor().getUsername(), message.getRecipient().getUsername())));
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
        CampaignMap map = session.getActiveMap();
        return new LiveSessionResponse(
                session.getPublicId(),
                session.getCampaign().getPublicId(),
                log.getPublicId(),
                log.getSessionNumber(),
                log.getTitle(),
                startedBy == null ? null : name(startedBy),
                session.getStartedAt(),
                session.getEndedAt(),
                map == null ? null : new LiveMapResponse(map.getPublicId(), map.getName(), map.getWidth(), map.getHeight(), MapGrid.of(map), MapFog.of(map))
        );
    }

    LiveMessageResponse toResponse(LiveMessage message) {
        User author = message.getAuthor();
        User recipient = message.getRecipient();
        RollDetail detail = message.getRollDetail() == null ? null
                : jsonMapper.readValue(message.getRollDetail(), RollDetail.class);
        return new LiveMessageResponse(
                message.getPublicId(),
                message.getLiveSession().getPublicId(),
                message.getKind(),
                message.getAudience(),
                author == null ? null : author.getUsername(),
                author == null ? null : name(author),
                message.getSpeakerName(),
                message.getSpeakerKind(),
                recipient == null ? null : recipient.getUsername(),
                recipient == null ? null : name(recipient),
                message.getText(),
                message.getRollExpression(),
                message.getRollTotal(),
                message.getRollBreakdown(),
                detail,
                detail == null || author == null ? null : DiceSkin.of(author),
                message.getCreatedAt()
        );
    }
}
