package com.seanfulton.MythKeeper.campaign.character.sheet.entity;

import java.time.LocalDateTime;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import com.seanfulton.MythKeeper.common.publicid.PublicEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** The fields and formulas of a game system's sheet. The ones MythKeeper ships come from migrations. */
@Entity
@Table(name = "sheet_template")
@Getter
@Setter
@NoArgsConstructor
public class SheetTemplate extends PublicEntity {

    /** The template of characters that have no other. */
    public static final String BASIC = "basic";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 40)
    private String templateKey;

    @Column(nullable = false, length = 100)
    private String name;

    /** Goes up whenever the definition changes. */
    @Column(nullable = false)
    private Integer version = 1;

    /** A SheetDefinition as JSON. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb")
    private String definition;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    @Column(nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = createdAt;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
