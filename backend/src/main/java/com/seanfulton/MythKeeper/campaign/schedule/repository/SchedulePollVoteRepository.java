package com.seanfulton.MythKeeper.campaign.schedule.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.seanfulton.MythKeeper.campaign.schedule.entity.*;
import com.seanfulton.MythKeeper.user.entity.User;

public interface SchedulePollVoteRepository extends JpaRepository<SchedulePollVote, Long> {

    List<SchedulePollVote> findByOptionIn(Collection<SchedulePollOption> options);

    Optional<SchedulePollVote> findByOptionAndUser(SchedulePollOption option, User user);
}
