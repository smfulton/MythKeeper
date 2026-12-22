package com.seanfulton.MythKeeper.campaign.map.drawing;

import java.util.List;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DrawingStepRepository extends JpaRepository<DrawingStep, Long> {

    @EntityGraph(attributePaths = {"drawing", "drawing.author"})
    List<DrawingStep> findByActionOrderByIdAsc(DrawingAction action);
}
