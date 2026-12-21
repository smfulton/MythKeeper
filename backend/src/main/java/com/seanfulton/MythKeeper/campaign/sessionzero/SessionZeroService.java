package com.seanfulton.MythKeeper.campaign.sessionzero;

import java.sql.Timestamp;
import java.time.Clock;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.live.dto.LiveEvent;
import com.seanfulton.MythKeeper.campaign.live.service.LiveDelivery;
import com.seanfulton.MythKeeper.campaign.repository.CampaignMemberRepository;
import com.seanfulton.MythKeeper.campaign.repository.CampaignRepository;
import com.seanfulton.MythKeeper.campaign.service.CampaignService.CampaignAccess;
import com.seanfulton.MythKeeper.campaign.sessionzero.SessionZeroDtos.MemberAnswer;
import com.seanfulton.MythKeeper.campaign.sessionzero.SessionZeroDtos.SessionZeroRequest;
import com.seanfulton.MythKeeper.campaign.sessionzero.SessionZeroDtos.SessionZeroResponse;
import com.seanfulton.MythKeeper.campaign.sessionzero.SessionZeroRepository.Acceptance;
import com.seanfulton.MythKeeper.common.exception.ConflictException;
import com.seanfulton.MythKeeper.user.entity.User;

import lombok.RequiredArgsConstructor;

/**
 * Session zero: tone, house rules and expectations a GM writes and each member accepts. A change asks everyone
 * again unless the GM says it is too small to; a member who accepted an older version is shown as such.
 * The lines and veils live in the safety feature and are shown beside it.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SessionZeroService {

    private final SessionZeroRepository repository;

    private final CampaignRepository campaigns;

    private final CampaignMemberRepository members;

    private final ApplicationEventPublisher events;

    private final Clock clock;

    public SessionZeroResponse get(CampaignAccess access, User user) {
        Campaign campaign = access.campaign();
        SessionZero zero = repository.findById(campaign.getId()).orElse(null);
        Map<Long, Acceptance> answers = repository.acceptances(campaign.getId()).stream()
                .collect(Collectors.toMap(Acceptance::getUserId, Function.identity()));
        Acceptance mine = answers.get(user.getId());
        return new SessionZeroResponse(
                zero == null ? null : zero.getTone(),
                zero == null ? null : zero.getHouseRules(),
                zero == null ? null : zero.getExpectations(),
                zero == null ? 0 : zero.getVersion(),
                zero == null ? null : zero.getUpdatedAt(),
                zero == null ? null : zero.getUpdatedBy(),
                mine == null ? null : mine.getVersion(),
                mine == null ? null : mine.getAcceptedAt(),
                !access.isOwnerOrDm() ? null : members.findByCampaignOrderByJoinedAtAsc(campaign).stream()
                        .map(member -> {
                            Acceptance answer = answers.get(member.getUser().getId());
                            return new MemberAnswer(member.getUser().getUsername(), member.getUser().getDisplayName(), member.getRole(),
                                    answer == null ? null : answer.getVersion(), answer == null ? null : answer.getAcceptedAt());
                        })
                        .toList());
    }

    /** OWNER/DM. Refused when someone else changed it since {@code version} was read. */
    @Transactional
    public SessionZeroResponse write(SessionZeroRequest request, CampaignAccess access, User user) {
        access.requireOwnerOrDm();
        Campaign campaign = campaigns.lockById(access.campaign().getId()).orElseThrow();
        SessionZero zero = repository.findById(campaign.getId()).orElse(null);
        int current = zero == null ? 0 : zero.getVersion();
        if (request.version() != current) {
            throw new ConflictException("Session zero changed since you opened it. Load it again and redo your change.");
        }
        String tone = clean(request.tone());
        String houseRules = clean(request.houseRules());
        String expectations = clean(request.expectations());
        if (zero != null && Objects.equals(tone, zero.getTone()) && Objects.equals(houseRules, zero.getHouseRules())
                && Objects.equals(expectations, zero.getExpectations())) {
            return get(access, user);
        }
        if (zero == null) {
            zero = new SessionZero();
            zero.setCampaignId(campaign.getId());
        } else if (!Boolean.FALSE.equals(request.askAgain())) {
            zero.setVersion(zero.getVersion() + 1);
        }
        zero.setTone(tone);
        zero.setHouseRules(houseRules);
        zero.setExpectations(expectations);
        zero.setUpdatedAt(clock.instant());
        zero.setUpdatedBy(user.getDisplayName());
        repository.saveAndFlush(zero);
        tellTable(campaign);
        return get(access, user);
    }

    /** Any member, of the version they read: refused when it changed since. */
    @Transactional
    public SessionZeroResponse accept(int version, CampaignAccess access, User user) {
        Campaign campaign = access.campaign();
        SessionZero zero = repository.lock(campaign.getId())
                .orElseThrow(() -> new ConflictException("There is no session zero to accept yet."));
        if (version != zero.getVersion()) {
            throw new ConflictException("Session zero changed since you read it. Read it again before you accept it.");
        }
        repository.accept(campaign.getId(), user.getId(), version, Timestamp.from(clock.instant()));
        tellTable(campaign);
        return get(access, user);
    }

    /** Copies it, without anyone's answers, to another campaign (a duplicate or an import). */
    @Transactional
    public void copy(String tone, String houseRules, String expectations, Campaign to, User by) {
        if (clean(tone) == null && clean(houseRules) == null && clean(expectations) == null) {
            return;
        }
        SessionZero zero = new SessionZero();
        zero.setCampaignId(to.getId());
        zero.setTone(clean(tone));
        zero.setHouseRules(clean(houseRules));
        zero.setExpectations(clean(expectations));
        zero.setUpdatedAt(clock.instant());
        zero.setUpdatedBy(by.getDisplayName());
        repository.save(zero);
    }

    private void tellTable(Campaign campaign) {
        events.publishEvent(LiveDelivery.toTable(new LiveEvent(LiveEvent.Type.SESSION_ZERO_CHANGED, campaign.getPublicId(), null, null)));
    }

    private static String clean(String text) {
        return text == null || text.isBlank() ? null : text.strip();
    }
}
