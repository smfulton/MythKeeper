package com.seanfulton.MythKeeper.campaign.character.entity;

import java.time.LocalDateTime;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import com.seanfulton.MythKeeper.campaign.character.sheet.entity.SheetTemplate;
import com.seanfulton.MythKeeper.campaign.entity.Campaign;
import com.seanfulton.MythKeeper.campaign.entity.CreatureSize;
import com.seanfulton.MythKeeper.campaign.image.TokenImage;
import com.seanfulton.MythKeeper.common.publicid.PublicEntity;
import com.seanfulton.MythKeeper.user.entity.User;

import jakarta.persistence.*;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;


@Entity
@Table(name = "player_character")
@Getter
@Setter
@NoArgsConstructor
public class PlayerCharacter extends PublicEntity {


    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;



    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(
            name = "campaign_id",
            nullable = false
    )
    private Campaign campaign;



    /** The member playing this character; null while it is unclaimed. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "owner_id")
    private User owner;



    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by_id")
    private User createdBy;



    private LocalDateTime claimedAt;



    /** While unclaimed: the only member who may claim it. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reserved_for_id")
    private User reservedFor;



    /** While unclaimed: the player whose claim waits for the GM. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "claim_requested_by_id")
    private User claimRequestedBy;



    @Column(nullable = false)
    private String name;



    private String race;



    @Column(name = "class_name")
    private String className;



    @Column(nullable = false)
    private Integer level = 1;



    /** Experience points. Only awards change them. */
    @Column(nullable = false)
    private long xp;



    /** New tokens of this character start with it. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private CreatureSize creatureSize = CreatureSize.MEDIUM;



    /** Shown on its tokens; null for the plain circle. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "image_id")
    private TokenImage image;



    @Column(columnDefinition = "TEXT")
    private String description;



    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sheet_template_id", nullable = false)
    private SheetTemplate sheetTemplate;



    /** The sheet's values as a JSON object, by field key. Read them through SheetTemplateService. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb")
    private String sheetValues = "{}";



    /** What was filled in on the templates used before: a JSON object of sheetValues, by template key. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb")
    private String otherSheetValues = "{}";



    @Column(nullable = false)
    private LocalDateTime createdAt;



    @Column(nullable = false)
    private LocalDateTime updatedAt;



    /** Gives the character to a member or, with null, back to the unclaimed pool. */
    public void changeOwner(User newOwner) {

        owner = newOwner;

        claimedAt = newOwner == null ? null : LocalDateTime.now();

        reservedFor = null;

        claimRequestedBy = null;

    }



    @PrePersist
    protected void onCreate() {

        createdAt = LocalDateTime.now();

        updatedAt = LocalDateTime.now();

    }



    @PreUpdate
    protected void onUpdate() {

        updatedAt = LocalDateTime.now();

    }

}