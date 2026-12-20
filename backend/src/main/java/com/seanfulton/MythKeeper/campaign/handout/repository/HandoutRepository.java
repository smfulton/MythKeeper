package com.seanfulton.MythKeeper.campaign.handout.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.handout.entity.Handout;

import jakarta.persistence.LockModeType;

public interface HandoutRepository extends JpaRepository<Handout, Long> {

    /** With who has them. Which of them a player may see is decided by the service. */
    @Query("""
            select distinct h
            from Handout h
            left join fetch h.readers r
            left join fetch r.member m
            left join fetch m.user
            where h.campaign = :campaign
            """)
    List<Handout> findWithReaders(@Param("campaign") Campaign campaign);

    @Query("""
            select distinct h
            from Handout h
            left join fetch h.readers r
            left join fetch r.member m
            left join fetch m.user
            where h.id in :ids
            """)
    List<Handout> findWithReadersByIdIn(@Param("ids") Collection<Long> ids);

    Optional<Handout> findByIdAndCampaign(Long id, Campaign campaign);

    /** Locked until the transaction ends, so changes by two GMs take turns. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select h from Handout h where h.id = :id and h.campaign = :campaign")
    Optional<Handout> lockByIdAndCampaign(@Param("id") Long id, @Param("campaign") Campaign campaign);
}
