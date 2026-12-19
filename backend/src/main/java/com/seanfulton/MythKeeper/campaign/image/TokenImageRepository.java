package com.seanfulton.MythKeeper.campaign.image;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.map.entity.CampaignMap;

import jakarta.persistence.LockModeType;

public interface TokenImageRepository extends JpaRepository<TokenImage, Long> {

    /** Locked until the transaction ends, so a picture can't be deleted while an undo takes it back. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from TokenImage i where i.id = :id and i.campaign = :campaign")
    Optional<TokenImage> lockByIdAndCampaign(@Param("id") Long id, @Param("campaign") Campaign campaign);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from TokenImage i where i.releasedAt < :before")
    List<TokenImage> lockReleasedBefore(@Param("before") Instant before);

    @Query("""
            select count(i) > 0 from TokenImage i
            where i = :image
              and (exists (select 1 from MapToken t where t.image = i)
                or exists (select 1 from PlayerCharacter c where c.image = i)
                or exists (select 1 from Npc n where n.image = i))
            """)
    boolean isUsed(@Param("image") TokenImage image);

    /** The pictures of the enemies on a map. */
    @Query("select i from TokenImage i where exists (select 1 from MapToken t where t.image = i and t.map = :map)")
    List<TokenImage> findOnMap(@Param("map") CampaignMap map);
}
