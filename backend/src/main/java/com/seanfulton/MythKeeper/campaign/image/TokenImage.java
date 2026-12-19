package com.seanfulton.MythKeeper.campaign.image;

import java.time.Instant;
import java.time.LocalDateTime;

import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.common.publicid.PublicEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * The picture of a character, an NPC or one or more enemy tokens. It never changes: a new picture is
 * a new TokenImage, so pages may keep one for as long as they like. See {@link TokenImageService}.
 */
@Entity
@Table(name = "token_image")
@Getter
@Setter
@NoArgsConstructor
public class TokenImage extends PublicEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "campaign_id", nullable = false)
    private Campaign campaign;

    /** Where StorageService keeps the file. Never sent to clients. */
    @Column(nullable = false, length = 200)
    private String storageKey;

    @Column(nullable = false, length = 50)
    private String contentType;

    @Column(nullable = false)
    private long sizeBytes;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    /** When the last enemy with it was removed; null while something uses it. */
    private Instant releasedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }
}
