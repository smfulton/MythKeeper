package com.seanfulton.MythKeeper.campaign.map.token.entity;

import java.time.LocalDateTime;
import java.util.List;

import com.seanfulton.MythKeeper.campaign.map.entity.CampaignMap;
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

/** Enemies on a map that the GM handles as one. Only GMs know of groups. */
@Entity
@Table(name = "map_token_group")
@Getter
@Setter
@NoArgsConstructor
public class TokenGroup extends PublicEntity {

    public static final int MAX_NAME = 100;

    /** The colours a group can be marked with on the map, in the order new groups take them. */
    public static final List<String> COLORS = List.of("amber", "cyan", "lime", "violet", "pink", "orange", "teal", "blue");

    /** The first colour no other group on the map has, or the next in turn when all are taken. */
    public static String nextColor(List<String> used) {
        for (String color : COLORS) {
            if (!used.contains(color)) {
                return color;
            }
        }
        return COLORS.get(used.size() % COLORS.size());
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "map_id", nullable = false)
    private CampaignMap map;

    @Column(nullable = false, length = MAX_NAME)
    private String name;

    /** One of {@link #COLORS}; null for none. */
    @Column(length = 10)
    private String color;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }
}
