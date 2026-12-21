package com.seanfulton.MythKeeper.campaign.session.service;

import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.seanfulton.MythKeeper.campaign.trash.DeletedItemService;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.Visibility;
import com.seanfulton.MythKeeper.campaign.live.repository.LiveSessionRepository;
import com.seanfulton.MythKeeper.campaign.service.CampaignService.CampaignAccess;
import com.seanfulton.MythKeeper.campaign.session.dto.GameSessionRequest;
import com.seanfulton.MythKeeper.campaign.session.dto.GameSessionResponse;
import com.seanfulton.MythKeeper.campaign.session.entity.GameSession;
import com.seanfulton.MythKeeper.campaign.session.repository.GameSessionRepository;
import com.seanfulton.MythKeeper.common.exception.BadRequestException;
import com.seanfulton.MythKeeper.common.exception.ConflictException;
import com.seanfulton.MythKeeper.common.exception.NotFoundException;
import com.seanfulton.MythKeeper.user.entity.User;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import lombok.RequiredArgsConstructor;

/**
 * The session log of a campaign. Callers pass the {@link CampaignAccess} from
 * CampaignService#getAccess, so membership is already checked.
 *
 * Rules: OWNER and DM create, edit and delete sessions and see everything.
 * Players see PUBLIC sessions only, never GM notes, and a GM_ONLY session reads
 * as "not found" to them so its existence isn't revealed.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class GameSessionService {

    private final GameSessionRepository repository;

    private final DeletedItemService deletedItems;

    private final LiveSessionRepository liveSessionRepository;

    private final EntityManager entityManager;

    public List<GameSessionResponse> getSessions(CampaignAccess access) {
        Campaign campaign = access.campaign();
        List<GameSession> sessions = access.isOwnerOrDm()
                ? repository.findByCampaignOrderBySessionNumberDesc(campaign)
                : repository.findByCampaignAndVisibilityOrderBySessionNumberDesc(campaign, Visibility.PUBLIC);

        Set<Long> playedLive = liveSessionRepository.findPlayedGameSessionIds(campaign);
        return sessions.stream().map(session -> map(session, access, playedLive.contains(session.getId()))).toList();
    }

    public GameSessionResponse getSession(Long sessionId, CampaignAccess access) {
        return map(findVisible(sessionId, access), access);
    }

    @Transactional
    public GameSessionResponse createSession(GameSessionRequest request, CampaignAccess access, User author) {
        access.requireOwnerOrDm();
        Campaign campaign = access.campaign();

        Integer number = request.getSessionNumber();
        if (number == null) {
            number = repository.findMaxSessionNumber(campaign) + 1;
        } else if (repository.existsByCampaignAndSessionNumber(campaign, number)) {
            throw new ConflictException("Session " + number + " already exists in this campaign");
        }

        GameSession session = new GameSession();
        session.setCampaign(campaign);
        session.setCreatedBy(author);
        session.setSessionNumber(number);
        session.setVisibility(request.getVisibility() == null ? Visibility.PUBLIC : request.getVisibility());
        applyContent(session, request);

        return map(repository.save(session), access);
    }

    @Transactional
    public GameSessionResponse updateSession(Long sessionId, GameSessionRequest request, CampaignAccess access) {
        access.requireOwnerOrDm();
        GameSession session = findVisible(sessionId, access);
        // As it is now, locked: a note sent from the live table must not get lost in between.
        entityManager.refresh(session, LockModeType.PESSIMISTIC_WRITE);

        Integer number = request.getSessionNumber();
        if (number != null && !number.equals(session.getSessionNumber())) {
            if (repository.existsByCampaignAndSessionNumberAndIdNot(access.campaign(), number, session.getId())) {
                throw new ConflictException("Session " + number + " already exists in this campaign");
            }
            session.setSessionNumber(number);
        }
        if (request.getVisibility() != null) {
            session.setVisibility(request.getVisibility());
        }
        applyContent(session, request);

        return map(repository.saveAndFlush(session), access);
    }

    @Transactional
    public void deleteSession(Long sessionId, CampaignAccess access) {
        access.requireOwnerOrDm();
        GameSession session = findVisible(sessionId, access);
        deletedItems.sessionDeleted(session);
        repository.delete(session);
    }

    private void applyContent(GameSession session, GameSessionRequest request) {
        session.setTitle(request.getTitle().trim());
        session.setPlayedOn(request.getPlayedOn());
        session.setSummary(keepAddedLines(session.getSummary(), request.getBaseSummary(), request.getSummary(), "Summary"));
        session.setGmNotes(keepAddedLines(session.getGmNotes(), request.getBaseGmNotes(), request.getGmNotes(), "GM notes"));
    }

    /** The edited text, followed by any lines added to the stored text since the editor opened it. */
    private static String keepAddedLines(String stored, String base, String edited, String what) {
        String text = blankToNull(edited);
        if (stored == null || base == null) {
            return text;
        }
        String start = base.strip();
        boolean onlyAdded = stored.startsWith(start)
                && (start.isEmpty() || stored.startsWith("\n", start.length()));
        String added = onlyAdded ? blankToNull(stored.substring(start.length())) : null;
        if (added == null) {
            return text;
        }
        String result = text == null ? added : text + "\n" + added;
        if (result.length() > GameSessionRequest.MAX_TEXT) {
            throw new BadRequestException(what + " is too long with the notes added while you were editing ("
                    + GameSessionRequest.MAX_TEXT + " characters at most)");
        }
        return result;
    }

    /** Scoped to the campaign, and hidden from players unless PUBLIC: both read as 404. */
    private GameSession findVisible(Long sessionId, CampaignAccess access) {
        return repository.findByIdAndCampaign(sessionId, access.campaign())
                .filter(session -> session.getVisibility().isVisibleTo(access.role()))
                .orElseThrow(() -> new NotFoundException("Session not found"));
    }

    private GameSessionResponse map(GameSession session, CampaignAccess access) {
        return map(session, access, liveSessionRepository.existsByGameSession(session));
    }

    private GameSessionResponse map(GameSession session, CampaignAccess access, boolean playedLive) {
        boolean gm = access.isOwnerOrDm();
        User author = session.getCreatedBy();

        return GameSessionResponse.builder()
                .id(session.getPublicId())
                .campaignId(session.getCampaign().getPublicId())
                .sessionNumber(session.getSessionNumber())
                .title(session.getTitle())
                .playedOn(session.getPlayedOn())
                .summary(session.getSummary())
                .gmNotes(gm ? session.getGmNotes() : null)
                .visibility(session.getVisibility())
                .createdByUsername(author == null ? null : author.getUsername())
                .createdByDisplayName(author == null ? null : author.getDisplayName())
                .editable(gm)
                .playedLive(playedLive)
                .createdAt(session.getCreatedAt())
                .updatedAt(session.getUpdatedAt())
                .build();
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
