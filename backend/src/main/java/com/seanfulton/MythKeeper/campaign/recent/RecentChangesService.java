package com.seanfulton.MythKeeper.campaign.recent;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.seanfulton.MythKeeper.campaign.service.CampaignService.CampaignAccess;
import com.seanfulton.MythKeeper.common.exception.BadRequestException;
import com.seanfulton.MythKeeper.user.entity.User;

import lombok.RequiredArgsConstructor;

/**
 * "Since last session": what changed in a campaign since its last live session ended, as the reader may see it,
 * to read before playing. Nothing is stored: it is worked out from what the features keep.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class RecentChangesService {

    static final int LIMIT = 100;

    /** When no live session has ended yet. */
    static final Duration DEFAULT_WINDOW = Duration.ofDays(14);

    /** How far back a chosen time may go. */
    static final Duration MAX_WINDOW = Duration.ofDays(366);

    private final RecentChangesRepository repository;

    private final Clock clock;

    /** {@code since}: a chosen time, or null for since the last live session ended. */
    public RecentChangesResponse get(Instant since, CampaignAccess access, User user) {
        Instant now = clock.instant();
        RecentChangesResponse.LastSession lastSession = null;
        Instant from;
        if (since != null) {
            if (since.isBefore(now.minus(MAX_WINDOW)) || since.isAfter(now)) {
                throw new BadRequestException("Choose a time within the last year");
            }
            from = since;
        } else {
            Optional<RecentChangesRepository.Ended> ended = repository.lastEnded(access.campaign().getId());
            from = ended.map(RecentChangesRepository.Ended::at).orElse(now.minus(DEFAULT_WINDOW));
            lastSession = ended
                    .filter(found -> found.sessionId() != null && (!found.gmOnly() || access.isOwnerOrDm()))
                    .map(found -> new RecentChangesResponse.LastSession(found.sessionId(), found.number(), found.title()))
                    .orElse(null);
        }
        List<RecentChange> changes = repository.find(access.campaign().getId(), user.getId(), access.isOwnerOrDm(), from, LIMIT + 1);
        boolean more = changes.size() > LIMIT;
        return new RecentChangesResponse(from, lastSession, more ? changes.subList(0, LIMIT) : changes, more);
    }
}
