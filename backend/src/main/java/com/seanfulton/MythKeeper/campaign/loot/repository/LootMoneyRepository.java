package com.seanfulton.MythKeeper.campaign.loot.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.seanfulton.MythKeeper.campaign.character.entity.PlayerCharacter;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.loot.entity.LootCurrency;
import com.seanfulton.MythKeeper.campaign.loot.entity.LootMoney;
import com.seanfulton.MythKeeper.campaign.loot.entity.LootTreasure;

public interface LootMoneyRepository extends JpaRepository<LootMoney, Long> {

    @EntityGraph(attributePaths = "currency")
    List<LootMoney> findByCampaignAndAmountGreaterThanOrderByCurrencyIdAsc(Campaign campaign, long amount);

    /** For players: nothing that is still in a treasure. */
    @EntityGraph(attributePaths = "currency")
    List<LootMoney> findByCampaignAndTreasureIsNullAndAmountGreaterThanOrderByCurrencyIdAsc(Campaign campaign, long amount);

    @EntityGraph(attributePaths = "currency")
    List<LootMoney> findByCharacterOrderByCurrencyIdAsc(PlayerCharacter character);

    @EntityGraph(attributePaths = "currency")
    List<LootMoney> findByTreasureOrderByCurrencyIdAsc(LootTreasure treasure);

    boolean existsByCurrencyAndAmountGreaterThan(LootCurrency currency, long amount);

    @Query("""
            select m from LootMoney m
            where m.currency = :currency
              and m.character.id is not distinct from :character and m.treasure.id is not distinct from :treasure
            """)
    Optional<LootMoney> findPurse(
            @Param("currency") LootCurrency currency, @Param("character") Long characterId, @Param("treasure") Long treasureId);
}
