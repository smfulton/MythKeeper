package com.seanfulton.MythKeeper.campaign.schedule.service;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.repository.CampaignMemberRepository;
import com.seanfulton.MythKeeper.campaign.schedule.dto.PollVoteRequest;
import com.seanfulton.MythKeeper.campaign.schedule.dto.SchedulePollRequest;
import com.seanfulton.MythKeeper.campaign.schedule.dto.SchedulePollResponse;
import com.seanfulton.MythKeeper.campaign.schedule.dto.ScheduledSessionResponse;
import com.seanfulton.MythKeeper.campaign.schedule.entity.SchedulePoll;
import com.seanfulton.MythKeeper.campaign.schedule.entity.SchedulePollOption;
import com.seanfulton.MythKeeper.campaign.schedule.entity.SchedulePollVote;
import com.seanfulton.MythKeeper.campaign.schedule.entity.ScheduledSession;
import com.seanfulton.MythKeeper.campaign.schedule.entity.ScheduledSessionAnswer;
import com.seanfulton.MythKeeper.campaign.schedule.repository.SchedulePollOptionRepository;
import com.seanfulton.MythKeeper.campaign.schedule.repository.SchedulePollRepository;
import com.seanfulton.MythKeeper.campaign.schedule.repository.SchedulePollVoteRepository;
import com.seanfulton.MythKeeper.campaign.schedule.repository.ScheduledSessionAnswerRepository;
import com.seanfulton.MythKeeper.campaign.schedule.repository.ScheduledSessionRepository;
import com.seanfulton.MythKeeper.campaign.service.CampaignService.CampaignAccess;
import com.seanfulton.MythKeeper.common.exception.BadRequestException;
import com.seanfulton.MythKeeper.common.exception.ConflictException;
import com.seanfulton.MythKeeper.common.exception.NotFoundException;
import com.seanfulton.MythKeeper.user.entity.User;

import lombok.RequiredArgsConstructor;

/**
 * Polls for a date. OWNER and DM ask, change, delete and pick; every member votes for themself and sees
 * all votes. Picking a date plans the session, takes the votes for that date over as answers, and ends the poll.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SchedulePollService {

    public static final int MAX_POLLS = 5;

    private final SchedulePollRepository repository;

    private final SchedulePollOptionRepository optionRepository;

    private final SchedulePollVoteRepository voteRepository;

    private final ScheduledSessionRepository sessionRepository;

    private final ScheduledSessionAnswerRepository answerRepository;

    private final CampaignMemberRepository memberRepository;

    private final ScheduledSessionService sessionService;

    private final ScheduleRules rules;

    public List<SchedulePollResponse> list(CampaignAccess access) {
        return map(repository.findByCampaignOrderByIdAsc(access.campaign()), access.campaign());
    }

    @Transactional
    public SchedulePollResponse create(SchedulePollRequest request, CampaignAccess access, User user) {
        access.requireOwnerOrDm();
        if (repository.countByCampaign(access.campaign()) >= MAX_POLLS) {
            throw new ConflictException("At most " + MAX_POLLS + " polls can be open; pick a date or delete one first");
        }
        SchedulePoll poll = new SchedulePoll();
        poll.setCampaign(access.campaign());
        SchedulePollResponse response = save(poll, request, List.of());
        rules.tell(poll, user);
        return response;
    }

    @Transactional
    public SchedulePollResponse update(Long id, SchedulePollRequest request, CampaignAccess access) {
        access.requireOwnerOrDm();
        SchedulePoll poll = lock(id, access);
        return save(poll, request, optionRepository.findByPollInOrderByStartsAtAsc(List.of(poll)));
    }

    @Transactional
    public void delete(Long id, CampaignAccess access) {
        access.requireOwnerOrDm();
        repository.remove(lock(id, access));
        rules.tellTable(access.campaign());
    }

    /** Only ever the caller's own vote. */
    @Transactional
    public SchedulePollResponse vote(Long id, Long optionId, PollVoteRequest request, CampaignAccess access, User user) {
        SchedulePoll poll = lock(id, access);
        SchedulePollOption option = requireOpenOption(optionId, poll);
        sessionService.requireStillMember(access.campaign(), user);
        SchedulePollVote vote = voteRepository.findByOptionAndUser(option, user).orElse(null);
        if (request.answer() == null) {
            if (vote != null) {
                voteRepository.delete(vote);
            }
        } else {
            if (vote == null) {
                vote = new SchedulePollVote();
                vote.setOption(option);
                vote.setCampaign(access.campaign());
                vote.setUser(user);
            }
            vote.setAnswer(request.answer());
            voteRepository.save(vote);
        }
        voteRepository.flush();
        rules.tellTable(access.campaign());
        return map(List.of(poll), access.campaign()).getFirst();
    }

    @Transactional
    public ScheduledSessionResponse pick(Long id, Long optionId, CampaignAccess access, User user) {
        access.requireOwnerOrDm();
        SchedulePoll poll = lock(id, access);
        SchedulePollOption option = requireOpenOption(optionId, poll);
        sessionService.requireRoom(access.campaign());

        ScheduledSession session = new ScheduledSession();
        session.setCampaign(access.campaign());
        session.setTitle(poll.getTitle());
        session.setStartsAt(option.getStartsAt());
        session.setEndsAt(option.getStartsAt().plus(Duration.ofMinutes(poll.getDurationMinutes())));
        session.setPlace(poll.getPlace());
        session.setNotes(poll.getNotes());
        sessionRepository.save(session);
        answerRepository.saveAllAndFlush(voteRepository.findByOptionIn(List.of(option)).stream()
                .map(vote -> answer(session, vote))
                .toList());
        repository.remove(poll);
        return sessionService.plan(session, user);
    }

    private static ScheduledSessionAnswer answer(ScheduledSession session, SchedulePollVote vote) {
        ScheduledSessionAnswer answer = new ScheduledSessionAnswer();
        answer.setSession(session);
        answer.setCampaign(session.getCampaign());
        answer.setUser(vote.getUser());
        answer.setAnswer(vote.getAnswer());
        return answer;
    }

    private SchedulePollResponse save(SchedulePoll poll, SchedulePollRequest request, List<SchedulePollOption> before) {
        Set<Instant> dates = request.dates().stream().map(ScheduleRules::toMinute).collect(Collectors.toCollection(TreeSet::new));
        if (dates.size() < 2) {
            throw new BadRequestException("Offer at least 2 different dates");
        }
        Set<Instant> had = before.stream().map(SchedulePollOption::getStartsAt).collect(Collectors.toSet());
        // A date that has passed since may stay; only new ones must be ahead.
        dates.stream().filter(date -> !had.contains(date)).forEach(rules::requireAhead);

        poll.setTitle(ScheduleRules.oneLine(request.title()));
        poll.setDurationMinutes(request.durationMinutes());
        poll.setPlace(ScheduleRules.blankToNull(request.place()));
        poll.setNotes(ScheduleRules.blankToNull(request.notes()));
        repository.saveAndFlush(poll);

        List<SchedulePollOption> gone = before.stream().filter(option -> !dates.contains(option.getStartsAt())).toList();
        if (!gone.isEmpty()) {
            optionRepository.remove(gone);
        }
        for (Instant date : dates) {
            if (!had.contains(date)) {
                SchedulePollOption option = new SchedulePollOption();
                option.setPoll(poll);
                option.setStartsAt(date);
                optionRepository.save(option);
            }
        }
        optionRepository.flush();
        rules.tellTable(poll.getCampaign());
        return map(List.of(poll), poll.getCampaign()).getFirst();
    }

    private SchedulePoll lock(Long id, CampaignAccess access) {
        return repository.lock(id, access.campaign()).orElseThrow(() -> new NotFoundException("Poll not found"));
    }

    private SchedulePollOption requireOpenOption(Long optionId, SchedulePoll poll) {
        SchedulePollOption option = optionRepository.findByIdAndPoll(optionId, poll)
                .orElseThrow(() -> new NotFoundException("That date is no longer in the poll"));
        if (!option.getStartsAt().isAfter(rules.now())) {
            throw new ConflictException("That date has passed");
        }
        return option;
    }

    private List<SchedulePollResponse> map(List<SchedulePoll> polls, Campaign campaign) {
        if (polls.isEmpty()) {
            return List.of();
        }
        List<SchedulePollOption> options = optionRepository.findByPollInOrderByStartsAtAsc(polls);
        MemberAnswers votes = new MemberAnswers(
                memberRepository.findByCampaignOrderByJoinedAtAsc(campaign), voteRepository.findByOptionIn(options),
                vote -> vote.getOption().getId(), SchedulePollVote::getUser, SchedulePollVote::getAnswer);
        Map<Long, List<SchedulePollResponse.Option>> byPoll = options.stream().collect(Collectors.groupingBy(
                option -> option.getPoll().getId(),
                Collectors.mapping(
                        option -> new SchedulePollResponse.Option(option.getPublicId(), option.getStartsAt(), votes.to(option.getId())),
                        Collectors.toList())));
        return polls.stream()
                .map(poll -> new SchedulePollResponse(poll.getPublicId(), poll.getTitle(), poll.getDurationMinutes(),
                        poll.getPlace(), poll.getNotes(), byPoll.getOrDefault(poll.getId(), List.of())))
                .toList();
    }
}
