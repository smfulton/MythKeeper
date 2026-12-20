package com.seanfulton.MythKeeper.campaign.safety.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.seanfulton.MythKeeper.campaign.live.entity.LiveSession;

/**
 * live_session.x_card_tap. The entity doesn't have the column, so that saving a session
 * (showing a map, say) can't write over a tap.
 */
public interface XCardRepository extends Repository<LiveSession, Long> {

    /** Returns 0 when no session is running. */
    @Modifying
    @Query(value = "update live_session set x_card_tap = :tap where campaign_id = :campaignId and ended_at is null", nativeQuery = true)
    int tap(@Param("campaignId") Long campaignId, @Param("tap") String tap);

    /** Only this tap: a newer one stays. */
    @Modifying
    @Query(value = "update live_session set x_card_tap = null where campaign_id = :campaignId and x_card_tap = :tap", nativeQuery = true)
    void close(@Param("campaignId") Long campaignId, @Param("tap") String tap);

    @Query(value = "select cast(x_card_tap as varchar) from live_session where campaign_id = :campaignId and ended_at is null and x_card_tap is not null", nativeQuery = true)
    Optional<String> findOpenTap(@Param("campaignId") Long campaignId);
}
