package com.seanfulton.MythKeeper.campaign.map.drawing;

import java.time.Instant;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import com.seanfulton.MythKeeper.campaign.map.entity.CampaignMap;
import com.seanfulton.MythKeeper.common.publicid.PublicEntity;
import com.seanfulton.MythKeeper.user.entity.User;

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

/** Something drawn or written on a map. Erasing a part changes its {@link #state}; erasing all of it makes that null. */
@Entity
@Table(name = "map_drawing")
@Getter
@Setter
@NoArgsConstructor
public class MapDrawing extends PublicEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "map_id", nullable = false)
    private CampaignMap map;

    /** Null once their account is deleted. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "author_id")
    private User author;

    /** Drawn as a GM: players get only what is not in the fog. */
    @Column(name = "by_gm", nullable = false)
    private boolean byGm;

    @Column(name = "gm_only", nullable = false)
    private boolean gmOnly;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(nullable = false, length = 7)
    private String color;

    /** How thick the line, or how high the text is, as a fraction of the map's width. */
    @Column(nullable = false)
    private double size;

    /** See-through, like a highlighter. */
    @Column(nullable = false)
    private boolean marker;

    /** A {@link DrawingState} as JSON; null when nothing is left of it. */
    @Column(columnDefinition = "text")
    private String state;

    /** Grows with every change of the state or of who sees it. */
    @Column(nullable = false)
    private long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
}
