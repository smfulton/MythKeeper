package com.seanfulton.MythKeeper.campaign.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.CampaignInvite;

public interface CampaignInviteRepository
        extends JpaRepository<CampaignInvite, Long> {

    Optional<CampaignInvite> findByInviteCode(String inviteCode);

    boolean existsByInviteCode(String inviteCode);

    Optional<CampaignInvite> findByIdAndCampaign(Long id, Campaign campaign);

    /** Invites that haven't expired yet, newest first. */
    @Query("""
            select i
            from CampaignInvite i
            where i.campaign = :campaign
              and (i.expiresAt is null or i.expiresAt > :now)
            order by i.createdAt desc
            """)
    List<CampaignInvite> findActive(
            @Param("campaign") Campaign campaign,
            @Param("now") LocalDateTime now
    );
}
