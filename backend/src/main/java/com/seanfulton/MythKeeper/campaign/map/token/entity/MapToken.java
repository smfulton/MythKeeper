package com.seanfulton.MythKeeper.campaign.map.token.entity;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

import com.seanfulton.MythKeeper.campaign.character.entity.PlayerCharacter;
import com.seanfulton.MythKeeper.campaign.entity.CreatureSize;
import com.seanfulton.MythKeeper.campaign.image.TokenImage;
import com.seanfulton.MythKeeper.campaign.map.entity.CampaignMap;
import com.seanfulton.MythKeeper.campaign.npc.entity.Npc;
import com.seanfulton.MythKeeper.common.publicid.PublicEntity;

import jakarta.persistence.*;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * A token on a map. x and y are fractions (0..1) of the map image's width and height, so a grid
 * or a new scale never moves anything. HP is a plain current / max pair and conditions are free
 * names, so nothing is tied to one game system. Both are unused while the character's sheet keeps them.
 */
@Entity
@Table(name = "map_token")
@Getter
@Setter
@NoArgsConstructor
public class MapToken extends PublicEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "map_id", nullable = false)
    private CampaignMap map;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private TokenKind kind;

    @Column(nullable = false)
    private int number;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "player_character_id")
    private PlayerCharacter character;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "npc_id")
    private Npc npc;

    /** Enemies only. */
    @Column(length = 100)
    private String name;

    /** Enemies only; see {@link #picture()}. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "image_id")
    private TokenImage image;



    /** Enemies only, and only the GM knows of it; null when it is in no group. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "group_id")
    private TokenGroup group;

    /** Enemies: the name players see when it isn't the GM's; null shows them the GM's. */
    @Column(name = "player_name", length = 100)
    private String playerName;

    @Column(nullable = false)
    private double x;

    @Column(nullable = false)
    private double y;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private CreatureSize creatureSize = CreatureSize.MEDIUM;

    /** Squares along each side, as {@link CreatureSize#allows} says; half a square for Tiny. */
    @Column(nullable = false)
    private double size = 1;

    /** Enemies only: the size they were added with; see {@link #normalSize()}. */
    @Enumerated(EnumType.STRING)
    @Column(name = "normal_size", length = 12)
    private CreatureSize enemyNormalSize;

    @Column(nullable = false)
    private int rotation;

    @Column(nullable = false)
    private boolean hidden;

    @Column(nullable = false)
    private boolean locked;

    private Integer hp;

    private Integer maxHp;

    /** One condition name per line. */
    @Column(columnDefinition = "TEXT")
    private String conditions;

    /** The score this token acts at, highest first; null when it isn't in the order. */
    private Integer initiative;

    @Column(nullable = false)
    private long version;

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

    public String code() {
        return kind.letter() + number;
    }

    public String displayName() {
        return switch (kind) {
            case PC -> character.getName();
            case NPC -> npc.getName();
            case ENEMY -> name;
        };
    }

    /** A character's or NPC's token shows theirs; null for the plain circle. */
    public TokenImage picture() {
        return switch (kind) {
            case PC -> character.getImage();
            case NPC -> npc.getImage();
            case ENEMY -> image;
        };
    }

    public void resize(CreatureSize newSize, double squares) {
        creatureSize = newSize;
        size = squares;
    }

    /** The size it has when nothing (such as an enlarge spell) changed it. */
    public CreatureSize normalSize() {
        return switch (kind) {
            case PC -> character.getCreatureSize();
            case NPC -> npc.getCreatureSize();
            case ENEMY -> enemyNormalSize;
        };
    }

    public List<String> conditionList() {
        return conditions == null || conditions.isBlank() ? List.of() : Arrays.asList(conditions.split("\n"));
    }

    public void setConditionList(List<String> list) {
        conditions = list == null || list.isEmpty() ? null : String.join("\n", list);
    }

    public void bumpVersion() {
        version++;
    }
}
