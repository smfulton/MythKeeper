package com.seanfulton.MythKeeper.campaign.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMember;
import com.seanfulton.MythKeeper.campaign.entity.CampaignMemberId;
import com.seanfulton.MythKeeper.user.entity.User;

public interface CampaignMemberRepository
        extends JpaRepository<CampaignMember, CampaignMemberId> {

    @EntityGraph(attributePaths = "user")
    List<CampaignMember> findByCampaignOrderByJoinedAtAsc(Campaign campaign);

    boolean existsByCampaignAndUser(Campaign campaign, User user);

    Optional<CampaignMember> findByCampaignAndUser(Campaign campaign, User user);

    @EntityGraph(attributePaths = "user")
    Optional<CampaignMember> findByCampaignAndUser_Username(Campaign campaign, String username);

    /** Every campaign the user belongs to, with campaign and owner loaded in one query. */
    @Query("""
            select cm
            from CampaignMember cm
            join fetch cm.campaign c
            join fetch c.owner
            where cm.user = :user
            order by c.createdAt desc
            """)
    List<CampaignMember> findMembershipsForUser(@Param("user") User user);
}
