package com.seanfulton.MythKeeper.campaign.character.sheet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.seanfulton.MythKeeper.campaign.character.sheet.engine.CompiledTemplate;
import com.seanfulton.MythKeeper.campaign.character.sheet.engine.InvalidTemplateException;
import com.seanfulton.MythKeeper.campaign.character.sheet.engine.SheetDefinition.Outcome;
import com.seanfulton.MythKeeper.campaign.character.sheet.engine.SheetDefinition.Rest;
import com.seanfulton.MythKeeper.campaign.character.sheet.engine.SheetDefinition.Roll;
import com.seanfulton.MythKeeper.campaign.character.sheet.engine.SheetPlay;
import com.seanfulton.MythKeeper.campaign.character.sheet.engine.SheetPlay.Recovery;
import com.seanfulton.MythKeeper.campaign.character.sheet.engine.SheetValues;
import com.seanfulton.MythKeeper.campaign.character.sheet.service.SheetTemplateService;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/** Play tracking without a database, on the 5th Edition preset as V25 stores it. */
class SheetPlayTest {

    private static final JsonMapper MAPPER = new JsonMapper();
    private static final CompiledTemplate FIFTH = fifthEdition();

    private static CompiledTemplate fifthEdition() {
        try (var in = SheetPlayTest.class.getResourceAsStream("/db/migration/V25__fifth_edition_play.sql")) {
            return SheetTemplateService.compile(new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\\$json\\$")[1]);
        } catch (IOException ex) {
            throw new IllegalStateException(ex);
        }
    }

    // --- Losing and gaining ---

    @ParameterizedTest
    @CsvSource(nullValues = "-", value = {
            // hp, maximum, temporary, change, hp after, temporary after
            "20, 30, 0, -7, 13, -",
            "20, 30, 5, -3, 20, 2",
            "20, 30, 5, -7, 18, -",
            "4, 30, 5, -50, 0, -",
            "20, 30, 5, 4, 24, 5",
            "28, 30, 0, 9, 30, -",
            "35, 30, 0, 5, 35, -",
            "35, 30, 0, -2, 33, -",
            "20, -, 0, 100, 120, -",
            "-, 30, 0, 8, 8, -"})
    void hitPoints_stopAtTheirEnds_andTemporaryOnesGoFirst(
            Integer hp, Integer max, int temporary, int change, long after, Long temporaryAfter) {
        Map<String, Object> values = values("{}");
        Map<String, Object> resource = new java.util.HashMap<>();
        resource.put("current", hp);
        resource.put("max", max);
        values.put("hp", SheetValues.check(FIFTH, FIFTH.fields().get("hp"), resource));
        values.put("temp_hp", (long) temporary);
        play(values).change(FIFTH.fields().get("hp"), change);
        assertEquals(after, ((Map<?, ?>) values.get("hp")).get("current"));
        Object left = values.get("temp_hp");
        assertEquals(temporaryAfter, Long.valueOf(0).equals(left) ? null : left);
    }

    @Test
    void risingFromZero_emptiesTheDeathSaves() {
        Map<String, Object> values = values("{'hp': {'current': 0, 'max': 30}, 'death_failures': 2, 'death_successes': 1, 'exhaustion': 1}");
        play(values).change(FIFTH.fields().get("hp"), 3);
        assertEquals(values("{'hp': {'current': 3, 'max': 30}, 'exhaustion': 1}"), values);

        values = values("{'hp': {'current': 3, 'max': 30}, 'death_failures': 2}");
        play(values).change(FIFTH.fields().get("hp"), 3);
        assertEquals(2L, values.get("death_failures"));
    }

    @Test
    void tracksAndCells_stopAtTheirEnds() {
        Map<String, Object> values = values("{'exhaustion': 5, 'features': [{'name': 'Rage', 'left': 1, 'max': 2}, {'name': 'Luck'}]}");
        var exhaustion = FIFTH.fields().get("exhaustion");
        play(values).change(exhaustion, 4);
        assertEquals(6L, values.get("exhaustion"));
        play(values).change(exhaustion, -6);
        assertNull(values.get("exhaustion"));

        var features = FIFTH.fields().get("features");
        var left = CompiledTemplate.column(features, "left");
        play(values).changeCell(features, left, 0, 5);
        play(values).changeCell(features, left, 1, 3);
        assertEquals(values("{'features': [{'name': 'Rage', 'left': 2, 'max': 2}, {'name': 'Luck', 'left': 3}]}"), values);
        play(values).changeCell(features, left, 0, -9);
        assertEquals(values("{'features': [{'name': 'Rage', 'left': 0, 'max': 2}, {'name': 'Luck', 'left': 3}]}"), values);
    }

    // --- Rests ---

    private static final String TIRED = """
            {'level': 5, 'hp': {'current': 12, 'max': 40}, 'temp_hp': 3, 'hit_dice': {'current': 1}, 'exhaustion': 2,
             'death_failures': 1, 'slots_1': {'current': 0, 'max': 4}, 'slots_2': {'current': 2, 'max': 2},
             'slots_3': {'current': 1}, 'pact_slots': {'current': 0, 'max': 2},
             'features': [{'name': 'Second Wind', 'left': 0, 'max': 1, 'recovers': 'short rest'},
                          {'name': 'Lucky', 'max': 3, 'recovers': 'Long rest'},
                          {'name': 'Wand', 'left': 1, 'recovers': 'Dawn'},
                          {'name': 'Boon', 'left': 0, 'max': 1, 'recovers': 'Never'}]}""";

    @Test
    void shortRest_givesBackWhatRecoversOnIt() {
        assertEquals(List.of("Pact slots left 0>2", "Second Wind 0>1"), recoveries("short", values(TIRED)));
    }

    @Test
    void longRest_givesBackTheRest_andLeavesOutWhatIsFull() {
        Map<String, Object> values = values(TIRED);
        assertEquals(List.of("Hit points 12>40", "Temporary hit points 3>0", "Hit dice left 1>5", "Death save failures 1>0",
                "Exhaustion 2>1", "Level 1 slots left 0>4", "Pact slots left 0>2", "Second Wind 0>1", "Lucky 0>3"),
                recoveries("long", values));

        SheetPlay play = play(values);
        play.recoveries(rest("long")).forEach(play::recover);
        // Level 3 slots and the wand have no maximum, so there is nothing to fill them up to.
        assertEquals(values("""
                {'level': 5, 'hp': {'current': 40, 'max': 40}, 'temp_hp': 0, 'hit_dice': {'current': 5}, 'exhaustion': 1,
                 'slots_1': {'current': 4, 'max': 4}, 'slots_2': {'current': 2, 'max': 2}, 'slots_3': {'current': 1},
                 'pact_slots': {'current': 2, 'max': 2},
                 'features': [{'name': 'Second Wind', 'left': 1, 'max': 1, 'recovers': 'short rest'},
                              {'name': 'Lucky', 'left': 3, 'max': 3, 'recovers': 'Long rest'},
                              {'name': 'Wand', 'left': 1, 'recovers': 'Dawn'},
                              {'name': 'Boon', 'left': 0, 'max': 1, 'recovers': 'Never'}]}"""), values);
        assertEquals(List.of("Exhaustion 1>0"), recoveries("long", values));
    }

    @ParameterizedTest
    @CsvSource({"5, 0, 2", "5, 4, 5", "1, 0, 1", "9, 2, 6"})
    void longRest_canReturnHalfTheHitDice(int level, int left, int after) {
        Map<String, Object> values = values("{'level': " + level + ", 'hit_dice': {'current': " + left + "}, 'half_hit_dice': true}");
        assertEquals(List.of("Hit dice left " + left + ">" + after), recoveries("long", values));
    }

    // --- What rolls lead to ---

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            // successes | failures | die | text | hp | successes after | failures after
            "0 | 0 | 10 | Success                  | 0 | 1 | 0",
            "0 | 0 |  9 | Failure                  | 0 | 0 | 1",
            "2 | 2 | 19 | Third success: stable    | 0 | 3 | 2",
            "2 | 2 |  2 | Third failure            | 0 | 2 | 3",
            "0 | 0 |  1 | Two failures             | 0 | 0 | 2",
            "0 | 1 |  1 | Third failure            | 0 | 0 | 3",
            "2 | 2 | 20 | Back up with 1 hit point | 1 | 0 | 0"})
    void deathSaves_areCounted(int successes, int failures, int die, String text, long hp, long successesAfter, long failuresAfter) {
        Roll roll = FIFTH.fields().get("death_successes").roll();
        Map<String, Object> values = values("{'hp': {'current': 0, 'max': 9}}");
        values.put("death_successes", (long) successes);
        values.put("death_failures", (long) failures);
        assertTrue(FIFTH.canRoll(roll, values));
        Outcome outcome = FIFTH.outcome(roll, values, die, die);
        assertEquals(text, outcome.text());
        play(values).apply(outcome, die, die);
        assertEquals(hp, ((Map<?, ?>) values.get("hp")).get("current"));
        assertEquals(successesAfter, values.getOrDefault("death_successes", 0L));
        assertEquals(failuresAfter, values.getOrDefault("death_failures", 0L));
        assertEquals(hp == 0 && successesAfter < 3 && failuresAfter < 3, FIFTH.canRoll(roll, values));
    }

    @Test
    void hitDice_areSpentToHeal() {
        Roll roll = FIFTH.fields().get("hit_dice").roll();
        Map<String, Object> values = values("{'level': 5, 'con': 14, 'hp': {'current': 10, 'max': 40}, 'hit_dice': {'current': 2}, 'hit_die': '3d8 and D10, d8'}");
        assertEquals(List.of("d8", "d10"), FIFTH.diceToChoose(roll, values));
        assertEquals("1d10+2", FIFTH.dice(roll, values, Map.of(), "d10"));
        play(values).apply(FIFTH.outcome(roll, values, 9, 7), 9, 7);
        assertEquals(Map.of("current", 19L, "max", 40L), values.get("hp"));
        play(values).apply(FIFTH.outcome(roll, values, -3, 1), -3, 1);
        assertEquals(Map.of("current", 20L, "max", 40L), values.get("hp"));
        assertEquals(Map.of("current", 0L), values.get("hit_dice"));
        assertFalse(FIFTH.canRoll(roll, values), "none left");
        assertFalse(FIFTH.canRoll(roll, values("{'hp': {'current': 9, 'max': 9}, 'hit_dice': {'current': 2}}")), "not hurt");
        assertEquals(List.of(), FIFTH.diceToChoose(roll, values("{'hit_die': 'word8, 5, d1, d20000'}")));
    }

    // --- Mistakes in a template ---

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "{'key': 'x', 'type': 'TRACK', 'label': 'X', 'boxes': 3, 'play': true} | can't have play",
            "{'key': 'x', 'type': 'NUMBER', 'label': 'X', 'min': 1, 'max': 30, 'profile': 'LEVEL', 'play': true} | can't have play",
            "{'key': 'x', 'type': 'RESOURCE', 'label': 'X', 'buffer': 'name'} | isn't a NUMBER field",
            "{'key': 'x', 'type': 'RESOURCE', 'label': 'X', 'buffer': 'luck'} | needs min 0",
            "{'key': 'x', 'type': 'RESOURCE', 'label': 'X', 'clears': ['luck']} | isn't a TRACK field",
            "{'key': 'x', 'type': 'RESOURCE', 'label': 'X', 'amounts': {'lose': 'Less'}} | needs 1 to 60 characters",
            "{'key': 'x', 'type': 'LIST', 'label': 'X', 'columns': [{'key': 'a', 'type': 'TEXT', 'label': 'A', 'play': true}]} | Only a NUMBER column",
            "{'key': 'x', 'type': 'LIST', 'label': 'X', 'columns': [{'key': 'a', 'type': 'NUMBER', 'label': 'A', 'maxColumn': 'a'}]} | another NUMBER column",
            "{'key': 'x', 'type': 'NUMBER', 'label': 'X', 'roll': {'dice': '@die'}} | isn't a number on this sheet",
            "{'key': 'x', 'type': 'NUMBER', 'label': 'X', 'roll': {'dice': '@die', 'die': 'luck'}} | isn't a TEXT field",
            "{'key': 'x', 'type': 'NUMBER', 'label': 'X', 'roll': {'dice': '1d6', 'when': '@total'}} | uses @total",
            "{'key': 'x', 'type': 'NUMBER', 'label': 'X', 'roll': {'dice': '1d6', 'when': '1 +'}} | wrong formula",
            "{'key': 'total', 'type': 'NUMBER', 'label': 'X', 'roll': {'dice': '1d6', 'outcomes': [{'text': 'A'}]}} | no field can have that key",
            "{'key': 'x', 'type': 'NUMBER', 'label': 'X', 'roll': {'dice': '1d6', 'outcomes': [{'effects': [{'field': 'gear', 'column': 'n'}]}]}} | only a rest",
            "{'key': 'x', 'type': 'NUMBER', 'label': 'X', 'roll': {'dice': '1d6', 'outcomes': [{'effects': [{'field': 'luck'}]}]}} | has no maximum"})
    void fields_thatDontMakeSense_areRefused(String field, String message) {
        refused(template(field, ""), message);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "{'field': 'nothing'} | can't change or that doesn't exist",
            "{'field': 'name', 'to': '1'} | isn't a RESOURCE, TRACK, NUMBER or LIST",
            "{'field': 'luck', 'to': '1', 'change': '1'} | both to and change",
            "{'field': 'luck', 'to': '@name'} | isn't a number on this sheet",
            "{'field': 'luck', 'to': '1', 'column': 'n'} | only a LIST",
            "{'field': 'luck', 'to': '1'}, {'field': 'luck', 'to': '2'} | twice",
            "{'field': 'gear', 'to': '1'} | one of its NUMBER columns",
            "{'field': 'gear', 'column': 'n'} | has no maximum",
            "{'field': 'gear', 'column': 'n', 'to': '1', 'where': 'n', 'is': ['a']} | where has to be a TEXT column",
            "{'field': 'gear', 'column': 'n', 'to': '1', 'where': 't'} | where has to be a TEXT column",
            "{'field': 'gear', 'column': 'n', 'to': '1', 'is': ['a']} | is without where"})
    void rests_thatDontMakeSense_areRefused(String effects, String message) {
        String fine = "{'key': 'x', 'type': 'NUMBER', 'label': 'X'}";
        refused(template(fine, ", 'rests': [{'key': 'r', 'label': 'R', 'recover': [" + effects + "]}]"), message);
        refused(template(fine, ", 'rests': [{'key': 'r', 'label': 'R', 'rolls': ['luck'], 'recover': [{'field': 'x', 'to': '1'}]}]"),
                "isn't a field with a roll");
    }

    // --- Helpers ---

    private static void refused(String template, String message) {
        InvalidTemplateException ex = assertThrows(InvalidTemplateException.class, () -> SheetTemplateService.compile(template));
        assertTrue(ex.getMessage().contains(message), ex.getMessage());
    }

    private static String template(String field, String more) {
        return ("{'sections': [{'key': 's', 'label': 'S', 'fields': [" + field
                + ", {'key': 'name', 'type': 'TEXT', 'label': 'Name'}, {'key': 'luck', 'type': 'NUMBER', 'label': 'Luck'}"
                + ", {'key': 'gear', 'type': 'LIST', 'label': 'Gear', 'columns': [{'key': 'n', 'type': 'NUMBER', 'label': 'N'}"
                + ", {'key': 't', 'type': 'TEXT', 'label': 'T'}]}]}]" + more + "}").replace('\'', '"');
    }

    private static SheetPlay play(Map<String, Object> values) {
        return new SheetPlay(FIFTH, values);
    }

    private static Rest rest(String key) {
        return FIFTH.definition().rests().stream().filter(rest -> rest.key().equals(key)).findFirst().orElseThrow();
    }

    private static List<String> recoveries(String rest, Map<String, Object> values) {
        return play(values).recoveries(rest(rest)).stream().map(SheetPlayTest::text).toList();
    }

    private static String text(Recovery recovery) {
        return recovery.label() + " " + (long) recovery.from() + ">" + (long) recovery.to();
    }

    /** As the service reads them. */
    private static Map<String, Object> values(String json) {
        return SheetValues.read(FIFTH, MAPPER.readValue(json.replace('\'', '"'), new TypeReference<Map<String, Object>>() {}));
    }
}
