package com.seanfulton.MythKeeper.campaign.character.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import com.seanfulton.MythKeeper.campaign.character.entity.PlayerCharacter;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.user.entity.User;

public interface PlayerCharacterRepository
        extends JpaRepository<PlayerCharacter, Long> {

    /** Owner is fetched in the same query so mapping doesn't trigger N+1 lookups. */
    @EntityGraph(attributePaths = "owner")
    List<PlayerCharacter> findByCampaignOrderByNameAsc(Campaign campaign);

    @EntityGraph(attributePaths = "owner")
    Optional<PlayerCharacter> findByIdAndCampaign(Long id, Campaign campaign);

    /** The user's own characters in the given campaigns, with campaign and owner loaded. */
    @EntityGraph(attributePaths = {"owner", "campaign"})
    List<PlayerCharacter> findByOwnerAndCampaignInOrderByNameAsc(User owner, Collection<Campaign> campaigns);

    long countByOwnerAndCampaignIn(User owner, Collection<Campaign> campaigns);
}
