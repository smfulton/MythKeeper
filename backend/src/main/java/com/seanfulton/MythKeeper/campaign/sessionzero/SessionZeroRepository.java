package com.seanfulton.MythKeeper.campaign.sessionzero;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

public interface SessionZeroRepository extends JpaRepository<SessionZero, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select z from SessionZero z where z.campaignId = :campaignId")
    Optional<SessionZero> lock(@Param("campaignId") Long campaignId);

    /** Accepted versions by user id. */
    @Query(value = "select user_id as \"userId\", version as \"version\", accepted_at as \"acceptedAt\" "
            + "from session_zero_acceptance where campaign_id = :campaignId", nativeQuery = true)
    List<Acceptance> acceptances(@Param("campaignId") Long campaignId);

    interface Acceptance {
        Long getUserId();

        Integer getVersion();

        Instant getAcceptedAt();
    }

    @Modifying
    @Query(value = "insert into session_zero_acceptance (campaign_id, user_id, version, accepted_at) "
            + "values (:campaignId, :userId, :version, :at) on conflict (campaign_id, user_id) "
            + "do update set version = excluded.version, accepted_at = excluded.accepted_at", nativeQuery = true)
    void accept(@Param("campaignId") Long campaignId, @Param("userId") Long userId, @Param("version") int version, @Param("at") Timestamp at);
}
