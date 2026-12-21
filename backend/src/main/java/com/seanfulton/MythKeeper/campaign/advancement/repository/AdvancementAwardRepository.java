package com.seanfulton.MythKeeper.campaign.advancement.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.seanfulton.MythKeeper.campaign.advancement.entity.AdvancementAward;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;

import jakarta.persistence.LockModeType;

public interface AdvancementAwardRepository extends JpaRepository<AdvancementAward, Long> {

    /** Newest first; the shares and their characters come along. */
    @EntityGraph(attributePaths = {"shares", "shares.character"})
    List<AdvancementAward> findTop200ByCampaignOrderByIdDesc(Campaign campaign);

    /** Locked until the transaction ends, so an award is taken back once. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from AdvancementAward a where a.id = :id and a.campaign = :campaign")
    Optional<AdvancementAward> lockByIdAndCampaign(@Param("id") Long id, @Param("campaign") Campaign campaign);
}
