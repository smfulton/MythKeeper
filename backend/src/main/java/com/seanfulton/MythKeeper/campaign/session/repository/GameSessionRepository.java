package com.seanfulton.MythKeeper.campaign.session.repository;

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
import com.seanfulton.MythKeeper.campaign.session.entity.GameSession;
import com.seanfulton.MythKeeper.user.entity.User;

public interface GameSessionRepository extends JpaRepository<GameSession, Long> {

    /** Newest first; the author is fetched in the same query to avoid N+1 lookups. */
    @EntityGraph(attributePaths = "createdBy")
    List<GameSession> findByCampaignOrderBySessionNumberDesc(Campaign campaign);

    @EntityGraph(attributePaths = "createdBy")
    List<GameSession> findByCampaignAndVisibilityOrderBySessionNumberDesc(
            Campaign campaign, Visibility visibility);

    @EntityGraph(attributePaths = "createdBy")
    Optional<GameSession> findByIdAndCampaign(Long id, Campaign campaign);

    boolean existsByCampaignAndSessionNumber(Campaign campaign, Integer sessionNumber);

    boolean existsByCampaignAndSessionNumberAndIdNot(Campaign campaign, Integer sessionNumber, Long id);

    @Query("select coalesce(max(s.sessionNumber), 0) from GameSession s where s.campaign = :campaign")
    int findMaxSessionNumber(@Param("campaign") Campaign campaign);

    /**
     * Sessions the user can see across all their campaigns: every session where they are
     * one of gmRoles, otherwise only those with the given (public) visibility.
     */
    @Query("""
            select count(s)
            from GameSession s, CampaignMember m
            where m.campaign = s.campaign
              and m.user = :user
              and (s.visibility = :visibility or m.role in :gmRoles)
            """)
    long countVisibleToUser(
            @Param("user") User user,
            @Param("visibility") Visibility visibility,
            @Param("gmRoles") Collection<CampaignRole> gmRoles);
}
