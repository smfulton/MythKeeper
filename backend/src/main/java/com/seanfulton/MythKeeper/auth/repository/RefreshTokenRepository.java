package com.seanfulton.MythKeeper.auth.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.seanfulton.MythKeeper.auth.entity.RefreshToken;
import com.seanfulton.MythKeeper.user.entity.User;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

    @EntityGraph(attributePaths = {"user"})
    Optional<RefreshToken> findByTokenHash(String tokenHash);

    /** True while the sign-in still has a usable token (it wasn't signed out). */
    boolean existsByFamilyIdAndRevokedAtIsNull(UUID familyId);

    /** The user's live tokens, the most recently renewed first: one per signed-in device. */
    @Query("select t from RefreshToken t where t.user = :user and t.revokedAt is null and t.expiresAt > :now"
            + " order by t.createdAt desc, t.id desc")
    List<RefreshToken> findLive(@Param("user") User user, @Param("now") Instant now);

    /** Signs a whole sign-in out: every token in the family that is still live. */
    @Modifying
    @Query("update RefreshToken t set t.revokedAt = :now where t.familyId = :family and t.revokedAt is null")
    int revokeFamily(@Param("family") UUID family, @Param("now") Instant now);

    /** Signs the user out everywhere, except (optionally) one sign-in to keep. */
    @Modifying
    @Query("update RefreshToken t set t.revokedAt = :now where t.user = :user and t.revokedAt is null"
            + " and (:keep is null or t.familyId <> :keep)")
    int revokeAllForUser(@Param("user") User user, @Param("keep") UUID keep, @Param("now") Instant now);

    @Modifying
    @Query("delete from RefreshToken t where t.expiresAt < :before")
    int deleteExpiredBefore(@Param("before") Instant before);
}
