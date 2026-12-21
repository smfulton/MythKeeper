package com.seanfulton.MythKeeper.campaign.journal.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.journal.entity.JournalEntry;
import com.seanfulton.MythKeeper.user.entity.User;

public interface JournalEntryRepository extends JpaRepository<JournalEntry, Long> {

    /** The reader's own entries and everyone's shared ones, newest first. */
    @Query("""
            select e from JournalEntry e
            join fetch e.author
            left join fetch e.session
            where e.campaign = :campaign and (e.shared = true or e.author = :reader)
            order by e.createdAt desc, e.id desc
            """)
    List<JournalEntry> findReadable(@Param("campaign") Campaign campaign, @Param("reader") User reader);

    Optional<JournalEntry> findByIdAndCampaign(Long id, Campaign campaign);

    long countByCampaignAndAuthor(Campaign campaign, User author);
}
