package com.seanfulton.MythKeeper.campaign.map.token.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.seanfulton.MythKeeper.campaign.character.entity.PlayerCharacter;
import com.seanfulton.MythKeeper.campaign.map.entity.CampaignMap;
import com.seanfulton.MythKeeper.campaign.map.token.entity.MapToken;
import com.seanfulton.MythKeeper.campaign.map.token.entity.TokenGroup;
import com.seanfulton.MythKeeper.campaign.map.token.entity.TokenKind;
import com.seanfulton.MythKeeper.campaign.npc.entity.Npc;

public interface MapTokenRepository extends JpaRepository<MapToken, Long> {

    @EntityGraph(attributePaths = {"character", "character.owner", "character.sheetTemplate", "character.image", "npc", "npc.image", "image", "group"})
    List<MapToken> findByMapOrderByKindAscNumberAsc(CampaignMap map);

    @EntityGraph(attributePaths = {"character", "character.owner", "character.sheetTemplate", "character.image", "npc", "npc.image", "image", "group"})
    Optional<MapToken> findByIdAndMap(Long id, CampaignMap map);

    @EntityGraph(attributePaths = {"character", "character.owner", "character.sheetTemplate", "character.image", "npc", "npc.image", "image", "group"})
    List<MapToken> findByMapAndPublicIdIn(CampaignMap map, Collection<String> publicIds);

    @EntityGraph(attributePaths = {"map", "map.campaign", "character", "character.owner", "character.sheetTemplate", "character.image"})
    List<MapToken> findByCharacter(PlayerCharacter character);

    @EntityGraph(attributePaths = {"map", "map.campaign", "npc", "npc.image"})
    List<MapToken> findByNpc(Npc npc);

    /**
     * A new version for the character's tokens. Not through the entities, which would also write back a
     * place that someone is changing at this moment.
     */
    @Modifying(flushAutomatically = true)
    @Query("update MapToken t set t.version = t.version + 1 where t.character = :character")
    void bumpVersions(@Param("character") PlayerCharacter character);

    @Modifying(flushAutomatically = true)
    @Query("update MapToken t set t.version = t.version + 1 where t.npc = :npc")
    void bumpVersions(@Param("npc") Npc npc);

    @EntityGraph(attributePaths = {"image", "group"})
    List<MapToken> findByMapAndGroup(CampaignMap map, TokenGroup group);

    boolean existsByMapAndCharacter(CampaignMap map, PlayerCharacter character);

    boolean existsByMapAndNpc(CampaignMap map, Npc npc);

    boolean existsByMapAndKindAndNumber(CampaignMap map, TokenKind kind, int number);
}
