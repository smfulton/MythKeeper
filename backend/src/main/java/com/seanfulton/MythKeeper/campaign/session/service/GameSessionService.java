package com.seanfulton.MythKeeper.campaign.session.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.Visibility;
import com.seanfulton.MythKeeper.campaign.service.CampaignService.CampaignAccess;
import com.seanfulton.MythKeeper.campaign.session.dto.GameSessionRequest;
import com.seanfulton.MythKeeper.campaign.session.dto.GameSessionResponse;
import com.seanfulton.MythKeeper.campaign.session.entity.GameSession;
import com.seanfulton.MythKeeper.campaign.session.repository.GameSessionRepository;
import com.seanfulton.MythKeeper.common.exception.ConflictException;
import com.seanfulton.MythKeeper.common.exception.NotFoundException;
import com.seanfulton.MythKeeper.user.entity.User;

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

    public List<GameSessionResponse> getSessions(CampaignAccess access) {
        Campaign campaign = access.campaign();
        List<GameSession> sessions = access.isOwnerOrDm()
                ? repository.findByCampaignOrderBySessionNumberDesc(campaign)
                : repository.findByCampaignAndVisibilityOrderBySessionNumberDesc(campaign, Visibility.PUBLIC);

        return sessions.stream().map(session -> map(session, access)).toList();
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
        repository.delete(findVisible(sessionId, access));
    }

    private void applyContent(GameSession session, GameSessionRequest request) {
        session.setTitle(request.getTitle().trim());
        session.setPlayedOn(request.getPlayedOn());
        session.setSummary(blankToNull(request.getSummary()));
        session.setGmNotes(blankToNull(request.getGmNotes()));
    }

    /** Scoped to the campaign, and hidden from players unless PUBLIC: both read as 404. */
    private GameSession findVisible(Long sessionId, CampaignAccess access) {
        return repository.findByIdAndCampaign(sessionId, access.campaign())
                .filter(session -> session.getVisibility().isVisibleTo(access.role()))
                .orElseThrow(() -> new NotFoundException("Session not found: " + sessionId));
    }

    private GameSessionResponse map(GameSession session, CampaignAccess access) {
        boolean gm = access.isOwnerOrDm();
        User author = session.getCreatedBy();

        return GameSessionResponse.builder()
                .id(session.getId())
                .campaignId(session.getCampaign().getId())
                .sessionNumber(session.getSessionNumber())
                .title(session.getTitle())
                .playedOn(session.getPlayedOn())
                .summary(session.getSummary())
                .gmNotes(gm ? session.getGmNotes() : null)
                .visibility(session.getVisibility())
                .createdByUsername(author == null ? null : author.getUsername())
                .createdByDisplayName(author == null ? null : author.getDisplayName())
                .editable(gm)
                .createdAt(session.getCreatedAt())
                .updatedAt(session.getUpdatedAt())
                .build();
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
