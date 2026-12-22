package com.seanfulton.MythKeeper.campaign.map.drawing;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** What an action did to one drawing. Null: it wasn't there before, or nothing was left after. */
@Entity
@Table(name = "map_drawing_step")
@Getter
@Setter
@NoArgsConstructor
public class DrawingStep {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "action_id", nullable = false)
    private DrawingAction action;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "drawing_id", nullable = false)
    private MapDrawing drawing;

    @Column(name = "state_before", columnDefinition = "text")
    private String before;

    @Column(name = "state_after", columnDefinition = "text")
    private String after;
}
