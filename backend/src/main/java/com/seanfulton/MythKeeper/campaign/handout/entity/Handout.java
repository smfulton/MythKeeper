package com.seanfulton.MythKeeper.campaign.handout.entity;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.common.publicid.PublicEntity;
import com.seanfulton.MythKeeper.user.entity.User;

import jakarta.persistence.*;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** A text, a picture or both that the GMs show to everyone or to chosen players. */
@Entity
@Table(name = "handout")
@Getter
@Setter
@NoArgsConstructor
public class Handout extends PublicEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "campaign_id", nullable = false)
    private Campaign campaign;

    @Column(nullable = false, length = 100)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String body;

    /** The picture's public id, new with every picture; null without one. */
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(length = 12)
    private String imageId;

    /** Where StorageService keeps the picture. Never sent to clients. */
    @Column(length = 200)
    private String imageKey;

    @Column(length = 50)
    private String imageType;

    private Long imageBytes;

    /** Set while every member has it, also those who join later. */
    private Instant shownToAllAt;

    /** The chosen players who have it; empty while everyone does. */
    @OneToMany(mappedBy = "handout", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<HandoutReader> readers = new ArrayList<>();

    @Column(nullable = false)
    private Instant createdAt;

    /** When this player was shown it, as far as they know; empty if they don't have it. */
    public Optional<Instant> shownTo(User user) {
        if (shownToAllAt != null) {
            return Optional.of(shownToAllAt);
        }
        return readers.stream()
                .filter(reader -> reader.getMember().getId().getUserId().equals(user.getId()))
                .map(HandoutReader::getShownAt)
                .findFirst();
    }
}
