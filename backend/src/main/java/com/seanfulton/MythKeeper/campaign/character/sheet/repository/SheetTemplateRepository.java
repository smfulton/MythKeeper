package com.seanfulton.MythKeeper.campaign.character.sheet.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.seanfulton.MythKeeper.campaign.character.sheet.entity.SheetTemplate;

public interface SheetTemplateRepository extends JpaRepository<SheetTemplate, Long> {

    Optional<SheetTemplate> findByTemplateKey(String templateKey);

    /** Oldest first, so Basic leads. */
    List<SheetTemplate> findAllByOrderByIdAsc();
}
