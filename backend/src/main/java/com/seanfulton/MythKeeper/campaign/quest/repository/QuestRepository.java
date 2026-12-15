package com.seanfulton.MythKeeper.campaign.quest.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.Visibility;
import com.seanfulton.MythKeeper.campaign.quest.entity.Quest;

public interface QuestRepository extends JpaRepository<Quest, Long> {

    /** Giver, location and author are fetched in the same query to avoid N+1 lookups. */
    @EntityGraph(attributePaths = {"createdBy", "giver", "location"})
    List<Quest> findByCampaignOrderByTitleAsc(Campaign campaign);

    @EntityGraph(attributePaths = {"createdBy", "giver", "location"})
    List<Quest> findByCampaignAndVisibilityOrderByTitleAsc(Campaign campaign, Visibility visibility);

    @EntityGraph(attributePaths = {"createdBy", "giver", "location"})
    Optional<Quest> findByIdAndCampaign(Long id, Campaign campaign);
}
