package com.seanfulton.MythKeeper.campaign.sample;

import java.util.List;
import java.util.Map;

import com.seanfulton.MythKeeper.campaign.backup.CampaignBackup;
import com.seanfulton.MythKeeper.campaign.entity.CreatureSize;
import com.seanfulton.MythKeeper.campaign.map.token.entity.TokenKind;

/**
 * {@code sample/campaign.json}: a campaign file, and what such a file doesn't hold. Things are tied together by
 * their names, which differ within each kind.
 *
 * @param daysAgo when each session was played, by its number; the others are still to come
 */
public record SampleFile(
        CampaignBackup backup,
        Map<Integer, Integer> daysAgo,
        List<Board> maps,
        List<Paper> handouts,
        Loot loot,
        List<Entry> journal
) {

    /** The pictures are 20 by 14 squares. {@code revealed}: areas out of the fog, as left, top, right, bottom; null for no fog. */
    public record Board(String file, String name, String location, List<List<Double>> revealed, List<Piece> tokens) {}

    /** {@code x} and {@code y} in squares. {@code name}: of the character, the NPC or the enemies. */
    public record Piece(TokenKind kind, String name, double x, double y, Integer count, String hpDice, Integer maxHp,
                        Boolean hidden, CreatureSize creatureSize, String playerName) {}

    public record Paper(String title, String body, String file, boolean shown) {}

    public record Loot(Hoard stash, Map<String, List<Item>> characters, List<Hoard> treasures) {}

    public record Hoard(String name, Map<String, Long> money, List<Item> items) {}

    public record Item(String name, long quantity, String notes, String gmNotes) {}

    public record Entry(String title, String body, boolean shared, int session) {}
}
