package com.seanfulton.MythKeeper.campaign.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.user.entity.User;

public interface CampaignRepository
        extends JpaRepository<Campaign, Long> {

    List<Campaign> findByOwner(
            User owner
    );

    @Query("""
            select cm.campaign
            from CampaignMember cm
            where cm.user = :user
            order by cm.campaign.createdAt desc
            """)
    List<Campaign> findCampaignsForUser(
            @Param("user") User user
    );
}