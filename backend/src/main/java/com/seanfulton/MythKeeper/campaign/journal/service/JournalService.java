package com.seanfulton.MythKeeper.campaign.journal.service;

import java.time.Clock;
import java.util.List;
import java.util.Objects;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.journal.dto.JournalEntryRequest;
import com.seanfulton.MythKeeper.campaign.journal.dto.JournalEntryResponse;
import com.seanfulton.MythKeeper.campaign.journal.entity.JournalEntry;
import com.seanfulton.MythKeeper.campaign.journal.repository.JournalEntryRepository;
import com.seanfulton.MythKeeper.campaign.live.dto.LiveEvent;
import com.seanfulton.MythKeeper.campaign.live.service.LiveDelivery;
import com.seanfulton.MythKeeper.campaign.service.CampaignService.CampaignAccess;
import com.seanfulton.MythKeeper.campaign.session.entity.GameSession;
import com.seanfulton.MythKeeper.campaign.session.repository.GameSessionRepository;
import com.seanfulton.MythKeeper.common.exception.ConflictException;
import com.seanfulton.MythKeeper.common.exception.NotFoundException;
import com.seanfulton.MythKeeper.user.entity.User;

import lombok.RequiredArgsConstructor;

/**
 * Members' own journals. Every member writes entries; a private one is only its author's, and for anyone
 * else, GMs included, it doesn't exist (404, and no event). A shared one is read by the whole table.
 * Only the author changes or deletes an entry.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class JournalService {

    static final int MAX_ENTRIES_PER_AUTHOR = 1000;

    private final JournalEntryRepository entries;

    private final GameSessionRepository sessions;

    private final ApplicationEventPublisher events;

    private final Clock clock;

    public List<JournalEntryResponse> list(CampaignAccess access, User user) {
        return entries.findReadable(access.campaign(), user).stream()
                .map(entry -> map(entry, access, user))
                .toList();
    }

    @Transactional
    public JournalEntryResponse create(JournalEntryRequest request, CampaignAccess access, User user) {
        Campaign campaign = access.campaign();
        if (entries.countByCampaignAndAuthor(campaign, user) >= MAX_ENTRIES_PER_AUTHOR) {
            throw new ConflictException("You have " + MAX_ENTRIES_PER_AUTHOR + " entries here. Delete some to write more.");
        }
        JournalEntry entry = new JournalEntry();
        entry.setCampaign(campaign);
        entry.setAuthor(user);
        entry.setCreatedAt(clock.instant());
        apply(entry, request, access);
        JournalEntry saved = entries.saveAndFlush(entry);
        if (saved.isShared()) {
            tellTable(campaign);
        }
        return map(saved, access, user);
    }

    @Transactional
    public JournalEntryResponse update(Long entryId, JournalEntryRequest request, CampaignAccess access, User user) {
        JournalEntry entry = own(entryId, access, user);
        boolean wasShared = entry.isShared();
        apply(entry, request, access);
        JournalEntry saved = entries.saveAndFlush(entry);
        if (wasShared || saved.isShared()) {
            tellTable(access.campaign());
        }
        return map(saved, access, user);
    }

    @Transactional
    public void delete(Long entryId, CampaignAccess access, User user) {
        JournalEntry entry = own(entryId, access, user);
        boolean wasShared = entry.isShared();
        entries.delete(entry);
        entries.flush();
        if (wasShared) {
            tellTable(access.campaign());
        }
    }

    // --- Helpers ---

    private void apply(JournalEntry entry, JournalEntryRequest request, CampaignAccess access) {
        entry.setTitle(request.title().strip());
        entry.setBody(request.body() == null ? "" : request.body().strip());
        entry.setShared(request.shared());
        entry.setSession(request.sessionId() == null ? null : session(request.sessionId(), access));
        entry.setUpdatedAt(clock.instant());
    }

    /** One the reader may see; hidden sessions don't exist for players. */
    private GameSession session(Long sessionId, CampaignAccess access) {
        return sessions.findByIdAndCampaign(sessionId, access.campaign())
                .filter(session -> session.getVisibility().isVisibleTo(access.role()))
                .orElseThrow(() -> new NotFoundException("Session not found"));
    }

    /** Someone else's entry reads as not found, also a shared one: nobody learns more by trying to change it. */
    private JournalEntry own(Long entryId, CampaignAccess access, User user) {
        return entries.findByIdAndCampaign(entryId, access.campaign())
                .filter(entry -> isAuthor(entry, user))
                .orElseThrow(() -> new NotFoundException("Journal entry not found"));
    }

    private static JournalEntryResponse map(JournalEntry entry, CampaignAccess access, User user) {
        GameSession session = entry.getSession();
        boolean seesSession = session != null && session.getVisibility().isVisibleTo(access.role());
        return new JournalEntryResponse(
                entry.getPublicId(),
                entry.getTitle(),
                entry.getBody(),
                entry.isShared(),
                name(entry.getAuthor()),
                isAuthor(entry, user),
                seesSession ? new JournalEntryResponse.Session(session.getPublicId(), session.getSessionNumber(), session.getTitle()) : null,
                entry.getCreatedAt(),
                entry.getUpdatedAt());
    }

    private static boolean isAuthor(JournalEntry entry, User user) {
        return Objects.equals(entry.getAuthor().getId(), user.getId());
    }

    private static String name(User user) {
        return user.getDisplayName() != null ? user.getDisplayName() : user.getUsername();
    }

    /** Carries nothing: open pages load the journal again. Private entries never cause one. */
    private void tellTable(Campaign campaign) {
        events.publishEvent(LiveDelivery.toTable(
                new LiveEvent(LiveEvent.Type.JOURNAL_CHANGED, campaign.getPublicId(), null, null)));
    }
}
