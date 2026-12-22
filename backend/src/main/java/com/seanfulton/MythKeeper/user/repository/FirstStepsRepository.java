package com.seanfulton.MythKeeper.user.repository;

import java.util.Collection;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.user.entity.User;

/** Yes-or-no questions about what someone has done so far. */
public interface FirstStepsRepository extends Repository<User, Long> {

    /** Someone else is in, or an invite is waiting to be used. */
    @Query("""
            select count(c) > 0 from Campaign c
            where c in :campaigns
              and (exists (select 1 from CampaignMember m where m.campaign = c and m.user <> :user)
                   or exists (select 1 from CampaignInvite i where i.campaign = c))
            """)
    boolean hasInvited(@Param("campaigns") Collection<Campaign> campaigns, @Param("user") User user);

    @Query("select count(m) > 0 from CampaignMap m where m.campaign in :campaigns")
    boolean hasMap(@Param("campaigns") Collection<Campaign> campaigns);

    /** Anywhere, by any command or in the chat. */
    @Query("select count(m) > 0 from LiveMessage m where m.author = :user and m.rollDetail is not null")
    boolean hasRolled(@Param("user") User user);

    /** Their own, or one they asked for and wait to get. */
    @Query("select count(p) > 0 from PlayerCharacter p where p.owner = :user or p.claimRequestedBy = :user")
    boolean hasCharacter(@Param("user") User user);

    @Query("select count(z) from SessionZero z where z.campaignId in :campaignIds")
    long sessionZeros(@Param("campaignIds") Collection<Long> campaignIds);

    /** Whichever version they accepted: a change afterwards isn't a first step. */
    @Query(value = "select count(*) from session_zero_acceptance where user_id = :userId and campaign_id in (:campaignIds)", nativeQuery = true)
    long acceptedSessionZeros(@Param("userId") Long userId, @Param("campaignIds") Collection<Long> campaignIds);
}
