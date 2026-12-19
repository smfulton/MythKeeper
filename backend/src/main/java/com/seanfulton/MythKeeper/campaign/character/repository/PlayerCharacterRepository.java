package com.seanfulton.MythKeeper.campaign.character.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

import com.seanfulton.MythKeeper.campaign.character.entity.PlayerCharacter;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.user.entity.User;

public interface PlayerCharacterRepository
        extends JpaRepository<PlayerCharacter, Long> {

    /** The people are fetched in the same query so mapping doesn't trigger N+1 lookups. */
    @EntityGraph(attributePaths = {"owner", "createdBy", "reservedFor", "claimRequestedBy", "sheetTemplate", "image"})
    List<PlayerCharacter> findByCampaignOrderByNameAsc(Campaign campaign);

    @EntityGraph(attributePaths = {"owner", "sheetTemplate", "image"})
    Optional<PlayerCharacter> findByIdAndCampaign(Long id, Campaign campaign);

    Optional<PlayerCharacter> findByPublicIdAndCampaign(String publicId, Campaign campaign);

    /**
     * The character, locked until the transaction ends. Every change goes through this, so two
     * players claiming at once take turns, and an edit can't undo a claim made at the same moment.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from PlayerCharacter c where c.id = :id and c.campaign = :campaign")
    Optional<PlayerCharacter> lockByIdAndCampaign(@Param("id") Long id, @Param("campaign") Campaign campaign);

    /** Characters the user plays or has asked for in this campaign: what the per-player limit counts. */
    @Query("""
            select count(c) from PlayerCharacter c
            where c.campaign = :campaign and (c.owner = :user or c.claimRequestedBy = :user)
            """)
    long countTakenBy(@Param("campaign") Campaign campaign, @Param("user") User user);

    /** Every character tied to the user here (playing, reserved or asked for), locked in id order. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select c from PlayerCharacter c
            where c.campaign = :campaign
              and (c.owner = :user or c.reservedFor = :user or c.claimRequestedBy = :user)
            order by c.id
            """)
    List<PlayerCharacter> lockAllTiedTo(@Param("campaign") Campaign campaign, @Param("user") User user);

    /** Campaigns where the user is a player without a character and could claim one now. */
    @Query("""
            select c from CampaignMember m join m.campaign c
            where m.user = :user
              and m.role = com.seanfulton.MythKeeper.campaign.entity.CampaignRole.PLAYER
              and c.claimsLocked = false
              and not exists (
                  select 1 from PlayerCharacter mine
                  where mine.campaign = c and (mine.owner = :user or mine.claimRequestedBy = :user))
              and exists (
                  select 1 from PlayerCharacter free
                  where free.campaign = c and free.owner is null and free.claimRequestedBy is null
                    and (free.reservedFor is null or free.reservedFor = :user))
            order by c.name
            """)
    List<Campaign> findCampaignsToPickIn(@Param("user") User user);

    /** The user's own characters in the given campaigns, with campaign and owner loaded. */
    @EntityGraph(attributePaths = {"owner", "campaign", "sheetTemplate", "image"})
    List<PlayerCharacter> findByOwnerAndCampaignInOrderByNameAsc(User owner, Collection<Campaign> campaigns);

    long countByOwnerAndCampaignIn(User owner, Collection<Campaign> campaigns);
}
