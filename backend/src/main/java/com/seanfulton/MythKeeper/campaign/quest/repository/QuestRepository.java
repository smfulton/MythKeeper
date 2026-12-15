package com.seanfulton.MythKeeper.campaign.quest.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.CampaignRole;
import com.seanfulton.MythKeeper.campaign.entity.Visibility;
import com.seanfulton.MythKeeper.campaign.quest.entity.Quest;
import com.seanfulton.MythKeeper.campaign.quest.entity.QuestStatus;
import com.seanfulton.MythKeeper.user.entity.User;

public interface QuestRepository extends JpaRepository<Quest, Long> {

    /** Giver, location and author are fetched in the same query to avoid N+1 lookups. */
    @EntityGraph(attributePaths = {"createdBy", "giver", "location"})
    List<Quest> findByCampaignOrderByTitleAsc(Campaign campaign);

    @EntityGraph(attributePaths = {"createdBy", "giver", "location"})
    List<Quest> findByCampaignAndVisibilityOrderByTitleAsc(Campaign campaign, Visibility visibility);

    @EntityGraph(attributePaths = {"createdBy", "giver", "location"})
    Optional<Quest> findByIdAndCampaign(Long id, Campaign campaign);

    /** Quests with the given status the user can see across all their campaigns (same rule as sessions). */
    @Query("""
            select count(q)
            from Quest q, CampaignMember m
            where m.campaign = q.campaign
              and m.user = :user
              and q.status = :status
              and (q.visibility = :visibility or m.role in :gmRoles)
            """)
    long countVisibleToUserByStatus(
            @Param("user") User user,
            @Param("status") QuestStatus status,
            @Param("visibility") Visibility visibility,
            @Param("gmRoles") Collection<CampaignRole> gmRoles);
}
