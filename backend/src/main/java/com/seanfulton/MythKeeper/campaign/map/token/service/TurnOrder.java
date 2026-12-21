package com.seanfulton.MythKeeper.campaign.map.token.service;

import java.util.HashMap;
import java.util.Map;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.seanfulton.MythKeeper.campaign.map.entity.CampaignMap;
import com.seanfulton.MythKeeper.campaign.map.token.entity.MapToken;

/**
 * Who acts when: highest initiative first; ties go to player characters, then NPCs, then enemies, a group's
 * together, by number. Enemies of one group with the same initiative take one turn together.
 */
final class TurnOrder {

    private static final Comparator<MapToken> ORDER = Comparator
            .comparing(MapToken::getInitiative, Comparator.reverseOrder())
            .thenComparing(MapToken::getKind);

    /** "Poisoned (3)": three more rounds. */
    private static final Pattern TIMED = Pattern.compile("(.*\\S)\\s*\\((\\d{1,3})\\)");

    private TurnOrder() {}

    static List<MapToken> of(Collection<MapToken> tokens) {
        List<MapToken> rolled = tokens.stream().filter(token -> token.getInitiative() != null).toList();
        // A group's tokens stay together, ranked by its lowest number: the page can work that out too.
        Map<Long, Integer> first = new HashMap<>();
        for (MapToken token : rolled) {
            if (token.getGroup() != null) {
                first.merge(token.getGroup().getId(), token.getNumber(), Math::min);
            }
        }
        Comparator<MapToken> byGroup = Comparator.comparing(
                token -> token.getGroup() == null ? Integer.MAX_VALUE : first.get(token.getGroup().getId()));
        return rolled.stream().sorted(ORDER.thenComparing(byGroup).thenComparing(MapToken::getNumber)).toList();
    }

    /** Moves to the next turn; after the last one the next round begins. */
    static void next(CampaignMap map, List<MapToken> order) {
        step(map, order, List.of());
    }

    /** Moves to the turn before; returns false at the very first turn. */
    static boolean previous(CampaignMap map, List<MapToken> order) {
        int index = indexOf(order, map.getTurnToken());
        if (index > 0) {
            map.setTurnToken(order.get(firstOfTurn(order, index - 1)));
            return true;
        }
        if (map.getCombatRound() <= 1 || order.isEmpty()) {
            return false;
        }
        map.setCombatRound(map.getCombatRound() - 1);
        map.setTurnToken(order.get(firstOfTurn(order, order.size() - 1)));
        return true;
    }

    /** Enemies of one group with the same initiative: one turn. Never a token with itself. */
    static boolean sameTurn(MapToken a, MapToken b) {
        return a.getGroup() != null && b.getGroup() != null && !a.getId().equals(b.getId())
                && a.getGroup().getId().equals(b.getGroup().getId()) && Objects.equals(a.getInitiative(), b.getInitiative());
    }

    /** Those who act in the turn of the given token: it and the rest of its group's turn. */
    static List<MapToken> turnOf(List<MapToken> order, MapToken acting) {
        int index = indexOf(order, acting);
        if (index < 0) {
            return List.of();
        }
        MapToken first = order.get(index);
        return order.stream().filter(token -> token == first || sameTurn(first, token)).toList();
    }

    private static int firstOfTurn(List<MapToken> order, int index) {
        while (index > 0 && sameTurn(order.get(index - 1), order.get(index))) {
            index--;
        }
        return index;
    }

    /**
     * Call before tokens leave the order. If it is the turn of one of them, the next one who stays
     * acts; when nobody stays, the combat is over. Returns true if the combat changed.
     */
    static boolean leave(CampaignMap map, List<MapToken> order, Collection<MapToken> leaving) {
        if (map.getCombatRound() == 0) {
            return false;
        }
        if (order.stream().allMatch(token -> indexOf(leaving, token) >= 0)) {
            end(map);
            return true;
        }
        if (map.getTurnToken() == null || indexOf(leaving, map.getTurnToken()) < 0) {
            return false;
        }
        step(map, order, leaving);
        return true;
    }

    static void end(CampaignMap map) {
        map.setCombatRound(0);
        map.setTurnToken(null);
    }

    /** One round less on every timed condition ("Poisoned (3)"); those that run out are gone. */
    static List<String> tick(List<String> conditions) {
        List<String> result = new ArrayList<>();
        for (String condition : conditions) {
            Matcher timed = TIMED.matcher(condition);
            if (!timed.matches()) {
                result.add(condition);
            } else if (Integer.parseInt(timed.group(2)) > 1) {
                result.add(timed.group(1) + " (" + (Integer.parseInt(timed.group(2)) - 1) + ")");
            }
        }
        return result;
    }

    private static void step(CampaignMap map, List<MapToken> order, Collection<MapToken> skip) {
        int index = indexOf(order, map.getTurnToken());
        // The rest of a group acted with it; unless the acting one is leaving, then the next of them acts.
        MapToken acting = index >= 0 && indexOf(skip, order.get(index)) < 0 ? order.get(index) : null;
        for (int i = 1; i <= order.size(); i++) {
            int next = index + i;
            MapToken token = order.get(next % order.size());
            if (indexOf(skip, token) < 0 && (acting == null || !sameTurn(acting, token))) {
                if (next >= order.size()) {
                    map.setCombatRound(map.getCombatRound() + 1);
                }
                map.setTurnToken(token);
                return;
            }
        }
        end(map);
    }

    /** By id: the turn token may be an unloaded proxy of the same row. */
    private static int indexOf(Collection<MapToken> tokens, MapToken wanted) {
        int index = 0;
        for (MapToken token : tokens) {
            if (wanted != null && token.getId().equals(wanted.getId())) {
                return index;
            }
            index++;
        }
        return -1;
    }
}
