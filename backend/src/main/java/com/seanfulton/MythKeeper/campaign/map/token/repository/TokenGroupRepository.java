package com.seanfulton.MythKeeper.campaign.map.token.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.seanfulton.MythKeeper.campaign.map.entity.CampaignMap;
import com.seanfulton.MythKeeper.campaign.map.token.entity.TokenGroup;

public interface TokenGroupRepository extends JpaRepository<TokenGroup, Long> {

    Optional<TokenGroup> findByIdAndMap(Long id, CampaignMap map);

    /** The colours groups on the map have, for picking a new one's. */
    @Query("select g.color from TokenGroup g where g.map = :map and g.color is not null")
    List<String> colorsOn(@Param("map") CampaignMap map);

    /** Groups no token is in any more. */
    @Modifying(flushAutomatically = true)
    @Query("delete from TokenGroup g where g.map = :map and not exists (select t from MapToken t where t.group = g)")
    void deleteEmpty(@Param("map") CampaignMap map);
}
