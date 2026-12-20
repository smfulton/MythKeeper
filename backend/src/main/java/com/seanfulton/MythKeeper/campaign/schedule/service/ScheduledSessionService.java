package com.seanfulton.MythKeeper.campaign.schedule.service;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMember;
import com.seanfulton.MythKeeper.campaign.event.MemberRemovedEvent;
import com.seanfulton.MythKeeper.campaign.event.SessionScheduledEvent;
import com.seanfulton.MythKeeper.campaign.repository.CampaignMemberRepository;
import com.seanfulton.MythKeeper.campaign.repository.CampaignRepository;
import com.seanfulton.MythKeeper.campaign.schedule.dto.ScheduledSessionRequest;
import com.seanfulton.MythKeeper.campaign.schedule.dto.ScheduledSessionResponse;
import com.seanfulton.MythKeeper.campaign.schedule.dto.SessionAnswerRequest;
import com.seanfulton.MythKeeper.campaign.schedule.entity.ScheduledSession;
import com.seanfulton.MythKeeper.campaign.schedule.entity.ScheduledSessionAnswer;
import com.seanfulton.MythKeeper.campaign.schedule.repository.ScheduledSessionAnswerRepository;
import com.seanfulton.MythKeeper.campaign.schedule.repository.ScheduledSessionRepository;
import com.seanfulton.MythKeeper.campaign.service.CampaignService.CampaignAccess;
import com.seanfulton.MythKeeper.common.exception.CampaignNotFoundException;
import com.seanfulton.MythKeeper.common.exception.ConflictException;
import com.seanfulton.MythKeeper.common.exception.NotFoundException;
import com.seanfulton.MythKeeper.user.entity.User;

import lombok.RequiredArgsConstructor;

/**
 * The planned sessions. OWNER and DM plan, change and cancel them; every member sees them and says for
 * themself whether they are coming. A session that is over is no longer here: it reads as not found.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ScheduledSessionService {

    public static final int MAX_SESSIONS = 20;

    private final ScheduledSessionRepository repository;

    private final ScheduledSessionAnswerRepository answerRepository;

    private final CampaignMemberRepository memberRepository;

    private final CampaignRepository campaignRepository;

    private final ScheduleRules rules;

    public List<ScheduledSessionResponse> list(CampaignAccess access) {
        return map(repository.findByCampaignAndEndsAtAfterOrderByStartsAtAscIdAsc(access.campaign(), rules.now()), access.campaign());
    }

    @Transactional
    public ScheduledSessionResponse create(ScheduledSessionRequest request, CampaignAccess access, User user) {
        access.requireOwnerOrDm();
        rules.requireAhead(ScheduleRules.toMinute(request.startsAt()));
        requireRoom(access.campaign());
        ScheduledSession session = new ScheduledSession();
        session.setCampaign(access.campaign());
        write(session, request);
        return plan(session, user);
    }

    /** A new date clears the answers, since nobody has said yes to that one; another length or place keeps them. */
    @Transactional
    public ScheduledSessionResponse update(Long id, ScheduledSessionRequest request, CampaignAccess access, User user) {
        access.requireOwnerOrDm();
        ScheduledSession session = lock(id, access);
        Instant startsAt = ScheduleRules.toMinute(request.startsAt());
        boolean moved = !startsAt.equals(session.getStartsAt());
        if (moved) {
            rules.requireAhead(startsAt);
            answerRepository.deleteAllOf(session);
        }
        write(session, request);
        session.setRevision(session.getRevision() + 1);
        if (moved) {
            session.setRemindAt(rules.remindAt(startsAt));
            rules.tell(session, SessionScheduledEvent.Change.MOVED, user);
        }
        return save(session);
    }

    @Transactional
    public void cancel(Long id, CampaignAccess access, User user) {
        access.requireOwnerOrDm();
        ScheduledSession session = lock(id, access);
        rules.tell(session, SessionScheduledEvent.Change.CANCELLED, user);
        repository.remove(session);
        rules.tellTable(access.campaign());
    }

    /** Only ever the caller's own answer. */
    @Transactional
    public ScheduledSessionResponse answer(Long id, SessionAnswerRequest request, CampaignAccess access, User user) {
        ScheduledSession session = lock(id, access);
        if (!ScheduleRules.toMinute(request.startsAt()).equals(session.getStartsAt())) {
            throw new ConflictException("The date has changed. Look at the new one and answer again");
        }
        requireStillMember(access.campaign(), user);
        ScheduledSessionAnswer answer = answerRepository.findBySessionAndUser(session, user).orElse(null);
        if (request.answer() == null) {
            if (answer != null) {
                answerRepository.delete(answer);
            }
        } else {
            if (answer == null) {
                answer = new ScheduledSessionAnswer();
                answer.setSession(session);
                answer.setCampaign(access.campaign());
                answer.setUser(user);
            }
            answer.setAnswer(request.answer());
            answerRepository.save(answer);
        }
        answerRepository.flush();
        rules.tellTable(access.campaign());
        return map(List.of(session), access.campaign()).getFirst();
    }

    /** One session as a calendar file. */
    public String calendar(Long id, CampaignAccess access) {
        ScheduledSession session = repository.findByIdAndCampaignAndEndsAtAfter(id, access.campaign(), rules.now())
                .orElseThrow(ScheduledSessionService::notFound);
        return CalendarFile.of(session, access.campaign().getName(), rules.now());
    }

    /** The database has deleted their answers with the membership; open pages load the schedule again. */
    @EventListener
    public void onMemberRemoved(MemberRemovedEvent event) {
        campaignRepository.findById(event.campaignId()).ifPresent(rules::tellTable);
    }

    void requireRoom(Campaign campaign) {
        if (repository.countByCampaignAndEndsAtAfter(campaign, rules.now()) >= MAX_SESSIONS) {
            throw new ConflictException("At most " + MAX_SESSIONS + " sessions can be planned; cancel one first");
        }
    }

    /** Waits for a removal of this member in progress: whoever is gone can't answer any more. */
    void requireStillMember(Campaign campaign, User user) {
        memberRepository.lockByCampaignAndUser(campaign, user).orElseThrow(CampaignNotFoundException::new);
    }

    /** Saves a new session and lets the others know. */
    ScheduledSessionResponse plan(ScheduledSession session, User user) {
        session.setRemindAt(rules.remindAt(session.getStartsAt()));
        ScheduledSessionResponse response = save(session);
        rules.tell(session, SessionScheduledEvent.Change.PLANNED, user);
        return response;
    }

    private ScheduledSessionResponse save(ScheduledSession session) {
        repository.saveAndFlush(session);
        rules.tellTable(session.getCampaign());
        return map(List.of(session), session.getCampaign()).getFirst();
    }

    private ScheduledSession lock(Long id, CampaignAccess access) {
        return repository.lockUpcoming(id, access.campaign(), rules.now()).orElseThrow(ScheduledSessionService::notFound);
    }

    private static NotFoundException notFound() {
        return new NotFoundException("Planned session not found");
    }

    private static void write(ScheduledSession session, ScheduledSessionRequest request) {
        Instant startsAt = ScheduleRules.toMinute(request.startsAt());
        session.setTitle(ScheduleRules.oneLine(request.title()));
        session.setStartsAt(startsAt);
        session.setEndsAt(startsAt.plus(Duration.ofMinutes(request.durationMinutes())));
        session.setPlace(ScheduleRules.blankToNull(request.place()));
        session.setNotes(ScheduleRules.blankToNull(request.notes()));
    }

    private List<ScheduledSessionResponse> map(List<ScheduledSession> sessions, Campaign campaign) {
        if (sessions.isEmpty()) {
            return List.of();
        }
        List<CampaignMember> members = memberRepository.findByCampaignOrderByJoinedAtAsc(campaign);
        MemberAnswers answers = new MemberAnswers(members, answerRepository.findBySessionIn(sessions),
                answer -> answer.getSession().getId(), ScheduledSessionAnswer::getUser, ScheduledSessionAnswer::getAnswer);
        return sessions.stream()
                .map(session -> new ScheduledSessionResponse(
                        session.getPublicId(),
                        session.getTitle(),
                        session.getStartsAt(),
                        session.durationMinutes(),
                        session.getPlace(),
                        session.getNotes(),
                        answers.to(session.getId())))
                .toList();
    }
}
