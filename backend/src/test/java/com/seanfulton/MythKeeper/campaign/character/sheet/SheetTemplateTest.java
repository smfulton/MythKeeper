package com.seanfulton.MythKeeper.campaign.character.sheet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.seanfulton.MythKeeper.campaign.character.sheet.engine.CompiledTemplate;
import com.seanfulton.MythKeeper.campaign.character.sheet.engine.InvalidTemplateException;
import com.seanfulton.MythKeeper.campaign.character.sheet.engine.SheetValues;
import com.seanfulton.MythKeeper.campaign.character.sheet.service.SheetTemplateService;
import com.seanfulton.MythKeeper.common.exception.BadRequestException;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Templates and values without a database. sheetMath.test.ts runs the same sheet-cases.json. */
class SheetTemplateTest {

    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    private final JsonNode shared = sharedCases();
    private final CompiledTemplate template = SheetTemplateService.compile(shared.get("template").toString());

    static JsonNode sharedCases() {
        try (var in = SheetTemplateTest.class.getResourceAsStream("/sheet/sheet-cases.json")) {
            return MAPPER.readTree(in);
        } catch (IOException ex) {
            throw new IllegalStateException(ex);
        }
    }

    // --- Templates ---

    @Test
    void sharedCases_computeTheSameAsInThePage() {
        for (JsonNode test : shared.get("cases")) {
            Map<String, Double> computed = template.compute(map(test.get("values")));
            test.get("computed").properties().forEach(expected -> assertEquals(
                    expected.getValue().isNull() ? null : Double.valueOf(expected.getValue().asDouble()),
                    computed.get(expected.getKey()), test.get("name").asString() + ": " + expected.getKey()));
        }
    }

    @Test
    void summary_leavesOutPartsWithoutValues() {
        assertEquals("Level 5 · Elf Rogue · AC 16", template.summary(map(shared.get("cases").get(1).get("values"))));
        assertEquals("Level 2 · Elf · AC 10", template.summary(Map.of("level", 2, "race", "Elf")));
        assertEquals("AC 10", template.summary(Map.of()));
        assertNull(fields("{'key': 'a', 'type': 'TEXT', 'label': 'A'}").summary(Map.of("a", "x")));
    }

    @Test
    void publicPart_hasTheProfileAndPublicFieldsOnly() {
        assertEquals(List.of("profile", "core", "health"),
                template.publicDefinition().sections().stream().map(section -> section.key()).toList());
        assertEquals(List.of("armor"),
                template.publicDefinition().sections().get(1).fields().stream().map(field -> field.key()).toList());
        assertNull(template.publicDefinition().ranks());
        assertTrue(template.isPublic("luck_max"));
        assertTrue(template.isPublic("race"));
        assertFalse(template.isPublic("hp_max"));
        assertFalse(template.isPublic("dex_mod"));
        assertFalse(template.isPublic("notes"));
    }

    /** Fields that don't make sense, with a part of the message. Single quotes stand for double ones. */
    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '`', value = {
            "{'key': 'A', 'type': 'TEXT', 'label': 'A'}                              | The key A",
            "{'key': 'a', 'type': 'TEXT'}                                            | The label of a",
            "{'key': 'a', 'label': 'A'}                                              | has no type",
            "{'key': 'a', 'type': 'WHEEL', 'label': 'A'}                             | can't be read",
            "{'key': 'a', 'type': 'TEXT', 'label': 'A', 'colour': 'red'}             | can't be read",
            "{'key': 'a', 'type': 'TEXT', 'label': 'A', 'boxes': 3}                  | can't have boxes",
            "{'key': 'a', 'type': 'NUMBER', 'label': 'A', 'min': 5, 'max': 1}        | above its max",
            "{'key': 'a', 'type': 'TRACK', 'label': 'A'}                             | needs 1 to 30 boxes",
            "{'key': 'a', 'type': 'LIST', 'label': 'A', 'columns': []}               | needs 1 to 12 columns",
            "{'key': 'a', 'type': 'LIST', 'label': 'A', 'columns': [{'key': 'b', 'type': 'LIST', 'label': 'B'}]} | has to be TEXT",
            "{'key': 'a', 'type': 'SKILL', 'label': 'A', 'base': '1', 'ranks': 'x'}  | needs ranks",
            "{'key': 'a', 'type': 'SKILL', 'label': 'A', 'ranks': 'r'}               | The base of a is wrong",
            "{'key': 'a', 'type': 'ABILITY', 'label': 'A'}                           | The modifier of a is wrong",
            "{'key': 'a', 'type': 'CALCULATED', 'label': 'A', 'formula': '1 +'}      | The formula of a is wrong",
            "{'key': 'a', 'type': 'CALCULATED', 'label': 'A', 'formula': '@b'}       | doesn't exist",
            "{'key': 'b', 'type': 'TEXT', 'label': 'B'}, {'key': 'a', 'type': 'CALCULATED', 'label': 'A', 'formula': '@b'} | isn't a number",
            "{'key': 'a', 'type': 'TEXT', 'label': 'A'}, {'key': 'a', 'type': 'TEXT', 'label': 'A'} | two fields a",
            "{'key': 'a', 'type': 'ABILITY', 'label': 'A', 'modifier': '@a'}, {'key': 'a_mod', 'type': 'TEXT', 'label': 'M'} | same name",
            "{'key': 'a', 'type': 'TEXT', 'label': 'A', 'profile': 'LEVEL'}          | has to be a NUMBER",
            "{'key': 'a', 'type': 'NUMBER', 'label': 'A', 'profile': 'LEVEL'}        | min 1 and max 30",
            "{'key': 'a', 'type': 'TEXT', 'label': 'A', 'profile': 'RACE'}, {'key': 'b', 'type': 'TEXT', 'label': 'B', 'profile': 'RACE'} | Two fields",
            "{'key': 'a', 'type': 'TEXT', 'label': 'A', 'signed': true}              | can't have signed",
            "{'key': 'a', 'type': 'NUMBER', 'label': 'A', 'suggestions': ['x']}      | can't have suggestions",
            "{'key': 'a', 'type': 'TEXT', 'label': 'A', 'suggestions': []}           | 1 to 50 different texts",
            "{'key': 'a', 'type': 'TEXT', 'label': 'A', 'suggestions': ['x', 'x']}   | 1 to 50 different texts",
            "{'key': 'a', 'type': 'LIST', 'label': 'A', 'columns': [{'key': 'b', 'type': 'TEXT', 'label': 'B', 'signed': true}]} | Only a NUMBER column",
            "{'key': 'a', 'type': 'LIST', 'label': 'A', 'columns': [{'key': 'b', 'type': 'CHECKBOX', 'label': 'B', 'suggestions': ['x']}]} | Only a TEXT column",
            "{'key': 'a', 'type': 'LIST', 'label': 'A', 'columns': [{'key': 'b', 'type': 'TEXT', 'label': 'B', 'suggestions': [' ']}]} | 1 to 50 different texts",
            "null                                                                    | empty field"
    })
    void invalidFields_areRefused(String fields, String message) {
        assertRefused(message, () -> fields(fields));
    }

    @Test
    void circles_areRefused_andNamed() {
        assertRefused("in a circle: @a → @a", () -> fields("{'key': 'a', 'type': 'CALCULATED', 'label': 'A', 'formula': '@a + 1'}"));
        assertRefused("in a circle: @a → @b_mod → @c → @a", () -> fields(
                "{'key': 'a', 'type': 'CALCULATED', 'label': 'A', 'formula': '@b_mod'},"
                + "{'key': 'b', 'type': 'ABILITY', 'label': 'B', 'modifier': '@b + @c'},"
                + "{'key': 'c', 'type': 'CALCULATED', 'label': 'C', 'formula': '@a'}"));
        // Through the bonus of a rank nobody may have.
        assertRefused("in a circle: @s → @a → @s", () -> template("""
                {'sections': [{'key': 's', 'label': 'S', 'fields': [
                    {'key': 's', 'type': 'SKILL', 'label': 'S', 'base': '1', 'ranks': 'r'},
                    {'key': 'a', 'type': 'CALCULATED', 'label': 'A', 'formula': '@s'}]}],
                 'ranks': {'r': [{'key': 'no', 'label': 'No'}, {'key': 'yes', 'label': 'Yes', 'bonus': '@a'}]}}"""));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '`', value = {
            "'hp': 'n'                     | role hp has to name a field of type RESOURCE",
            "'defense': 't'                | role defense",
            "'speed': 'nothing'            | role speed",
            "'initiative': '1d20 * 2'      | role initiative",
            "'initiative': '1d20 + @t'     | isn't a number",
            "'summary': '{nothing}'        | role summary",
            "'conditions': {'list': 'n', 'name': 'name'}                   | a LIST with play",
            "'conditions': {'list': 'fixed', 'name': 'name'}               | a LIST with play",
            "'conditions': {'list': 'l'}                                   | a TEXT column of l",
            "'conditions': {'list': 'l', 'name': 'left'}                   | a TEXT column of l",
            "'conditions': {'list': 'l', 'name': 'name', 'rounds': 'x'}    | a NUMBER column of l with play",
            "'attack': 'n'                 | can't be read"
    })
    void invalidRoles_areRefused(String role, String message) {
        assertRefused(message, () -> template("{'sections': [{'key': 's', 'label': 'S', 'fields': ["
                + "{'key': 'n', 'type': 'NUMBER', 'label': 'N'}, {'key': 't', 'type': 'TEXT', 'label': 'T'},"
                + "{'key': 'l', 'type': 'LIST', 'label': 'L', 'play': true, 'columns': [{'key': 'name', 'type': 'TEXT', 'label': 'Name'},"
                + " {'key': 'left', 'type': 'NUMBER', 'label': 'Left', 'play': true}, {'key': 'x', 'type': 'NUMBER', 'label': 'X'}]},"
                + "{'key': 'fixed', 'type': 'LIST', 'label': 'F', 'columns': [{'key': 'name', 'type': 'TEXT', 'label': 'Name'}]}]}],"
                + "'roles': {" + role + "}}"));
    }

    // --- Rolls ---

    /** A field n, a calculated c (its half), a nothing (no result) and a list with numbers and typed dice. */
    private static CompiledTemplate rolling(String nRoll, String hitRoll, String damageRoll, String rules) {
        return template("""
                {'sections': [{'key': 's', 'label': 'S', 'fields': [
                    {'key': 'n', 'type': 'NUMBER', 'label': 'N', 'roll': %s},
                    {'key': 'c', 'type': 'CALCULATED', 'label': 'C', 'formula': '@n / 2'},
                    {'key': 'nothing', 'type': 'CALCULATED', 'label': 'X', 'formula': '1 / 0'},
                    {'key': 't', 'type': 'TEXT', 'label': 'T'},
                    {'key': 'list', 'type': 'LIST', 'label': 'List', 'columns': [
                        {'key': 'name', 'type': 'TEXT', 'label': 'Name'},
                        {'key': 'hit', 'type': 'NUMBER', 'label': 'Hit', 'roll': %s},
                        {'key': 'damage', 'type': 'TEXT', 'label': 'Damage', 'roll': %s},
                        {'key': 'notes', 'type': 'LONG_TEXT', 'label': 'Notes'}]}]}],
                 'rolls': %s}""".formatted(nRoll, hitRoll, damageRoll, rules));
    }

    private static final String HIT = "{'dice': '1d20 + @row.hit', 'label': '{name} · Attack', 'damage': 'damage'}";
    private static final String DAMAGE = "{'dice': '@row.damage'}";

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "1d20 + @n       | 3   | 1d20+3",
            "1d20 + @n       | -2  | 1d20-2",
            "1d20 - @n       | -2  | 1d20+2",
            "1d20 + @n       | 0   | 1d20",
            "@n + 2d6kh1 - 1 | 4   | 4+2d6kh1-1",
            "-@n + 1d4       | 4   | -4+1d4",
            "1d20 + @c       | 5   | 1d20+2",
            "1d20 + @c       | -5  | 1d20-3"
    })
    void dice_takeTheSheetsNumbers(String dice, long n, String expected) {
        CompiledTemplate sheet = rolling("{'dice': '" + dice + "'}", HIT, DAMAGE, "null");
        assertEquals(expected, sheet.dice(sheet.fields().get("n").roll(), Map.of("n", n), Map.of()));
    }

    @Test
    void dice_withoutAResultOrWithAnEmptyCell_areNothing() {
        CompiledTemplate sheet = rolling("{'dice': '1d20 + @nothing'}", HIT, DAMAGE, "null");
        assertNull(sheet.dice(sheet.fields().get("n").roll(), Map.of(), Map.of()));
        for (var column : sheet.fields().get("list").columns().subList(1, 3)) {
            assertNull(sheet.dice(column.roll(), Map.of(), Map.of("name", "Fireball")));
        }
    }

    @Test
    void listRolls_useTheirRow_andNameIt() {
        CompiledTemplate sheet = rolling("null", HIT, DAMAGE, "null");
        var hit = sheet.fields().get("list").columns().get(1);
        var damage = sheet.fields().get("list").columns().get(2);
        Map<String, Object> bow = Map.of("name", "Bow $1", "hit", 7L, "damage", "1d8 + 4");
        assertEquals("1d20+7", sheet.dice(hit.roll(), Map.of(), bow));
        assertEquals("Bow $1 · Attack", sheet.rollLabel(hit, bow));
        assertEquals("Attack", sheet.rollLabel(hit, Map.of("hit", 7L)));
        assertEquals("1d8 + 4", sheet.dice(damage.roll(), Map.of(), bow));
        assertEquals("Damage", sheet.rollLabel(damage, bow));
    }

    @Test
    void initiative_comesFromItsRole() {
        assertNull(rolling("null", "null", "null", "null").initiative(Map.of()));
        assertEquals("1d20+4", template.initiative(Map.of("dex", 18L)));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '`', value = {
            "{'dice': '1d20 * 2'}                    | null | null | null | The roll of n has to be dice",
            "{}                                      | null | null | null | The roll of n has to be dice",
            "{'dice': '1d1'}                         | null | null | null | The roll of n can't be rolled",
            "{'dice': '1d20 + @t'}                   | null | null | null | uses @t, which isn't a number",
            "{'dice': '1d20 + @row.hit'}             | null | null | null | uses @row.hit, which isn't a number",
            "{'dice': '1d20', 'label': ' '}          | null | null | null | The label of the roll of n",
            "{'dice': '1d20', 'damage': 'damage'}    | null | null | null | can't have damage",
            "null | {'dice': '1d20 + @row.name'}     | null | null | uses @row.name",
            "null | {'dice': '1d20', 'damage': 'x'}  | null | null | which isn't a column with a roll",
            "null | {'dice': '1d20', 'damage': 'damage'} | null | null | which isn't a column with a roll",
            "null | {'dice': '1d20', 'label': '{notes}'} | null | null | isn't a short column",
            "null | null | {'dice': '1d6'}           | null | has to be @row.damage",
            "null | null | null | {'advantage': 1}   | advantage has to be 2 to 1000",
            "null | null | null | {'critical': {'from': 20}} | needs from and damage",
            "null | null | null | {'critical': {'from': 20, 'damage': 'TRIPLE'}} | can't be read"
    })
    void invalidRolls_areRefused(String n, String hit, String damage, String rules, String message) {
        assertRefused(message, () -> rolling(n, hit, damage, rules));
    }

    @Test
    void otherFields_cantHaveARoll() {
        assertRefused("can't have roll", () -> fields("{'key': 'a', 'type': 'TEXT', 'label': 'A', 'roll': {'dice': '1d6'}}"));
        assertRefused("Only a NUMBER or TEXT column can have a roll", () -> fields(
                "{'key': 'a', 'type': 'LIST', 'label': 'A', 'columns': [{'key': 'b', 'type': 'CHECKBOX', 'label': 'B', 'roll': {'dice': '1d6'}}]}"));
    }

    @Test
    void notATemplate_isRefused() {
        for (String json : List.of("", "null", "[]", "{}", "{'sections': []}", "{'sections': [null]}",
                "{'sections': [{'key': 's', 'label': 'S', 'fields': []}]}", "nonsense")) {
            assertThrows(InvalidTemplateException.class, () -> template(json), json);
        }
    }

    // --- Values ---

    @Test
    void values_thatFit_areKept() {
        assertEquals(18L, check("dex", 18));
        assertEquals(18L, check("dex", 18.0));
        assertEquals("Elf", check("race", "  Elf "));
        assertEquals(true, check("armored", true));
        assertEquals("expert", check("stealth", "expert"));
        assertEquals(Map.of("current", 40L), check("hp", map("{'current': 40, 'max': null}")));
        assertEquals(Map.of("current", 1L, "max", 3L), check("luck", map("{'current': 1, 'max': 3}")));
        assertEquals(List.of(Map.of("item", "Rope", "weight", 2.5)), check("gear",
                List.of(map("{'item': 'Rope', 'weight': 2.5, 'worn': false, 'gone': 1}"), Map.of(), map("{'item': ' '}"))));
    }

    @Test
    void values_thatAreEmpty_becomeNothing() {
        assertNull(check("race", "  "));
        assertNull(check("dex", null));
        assertNull(check("armored", false));
        assertNull(check("failures", 0));
        assertNull(check("hp", Map.of()));
        assertNull(check("gear", List.of()));
    }

    @Test
    void values_thatDontFit_areRefused() {
        assertWrong("dex", "18", "wrong kind");
        assertWrong("dex", 31, "at most 30");
        assertWrong("dex", 0, "at least 1");
        assertWrong("dex", 10.5, "whole number");
        assertWrong("speed", 1e10, "too large");
        assertWrong("race", 5, "wrong kind");
        assertWrong("race", "x".repeat(101), "at most 100");
        assertWrong("pronouns", "x".repeat(201), "at most 200");
        assertWrong("notes", "x".repeat(20_001), "at most 20000");
        assertWrong("notes", "a\0b", "wrong kind");
        assertWrong("armored", "yes", "wrong kind");
        assertWrong("stealth", "legendary", "doesn't have that rank");
        assertWrong("failures", 4, "at most 3");
        assertWrong("hp", 5, "wrong kind");
        assertWrong("hp", Map.of("max", 5), "is calculated");
        assertWrong("hp", Map.of("current", -1), "at least 0");
        assertWrong("luck", Map.of("temp", 5), "wrong kind");
        assertWrong("gear", Map.of(), "wrong kind");
        assertWrong("gear", List.of("Rope"), "wrong kind");
        assertWrong("gear", List.of(Map.of("qty", 1.5)), "Gear, Qty has to be a whole number");
        assertWrong("gear", Collections.nCopies(201, Map.of("item", "Rope")), "at most 200 rows");
        assertWrong("armor", 12, "is calculated");
    }

    @Test
    void read_dropsWhatTheTemplateNoLongerFits() {
        Map<String, Object> stored = map(
                "{'dex': 99, 'str': 12, 'gone': 'x', 'stealth': 'legendary', 'armor': 3, 'pronouns': 'they/them'}");
        assertEquals(Map.of("str", 12L, "pronouns", "they/them"), SheetValues.read(template, stored));
    }

    // --- Helpers ---

    private Object check(String key, Object value) {
        return SheetValues.check(template, template.fields().get(key), value);
    }

    private void assertWrong(String key, Object value, String message) {
        var error = assertThrows(BadRequestException.class, () -> check(key, value), key);
        assertTrue(error.getMessage().contains(message), error.getMessage());
    }

    private static void assertRefused(String message, Runnable compile) {
        var error = assertThrows(InvalidTemplateException.class, compile::run);
        assertTrue(error.getMessage().contains(message), error.getMessage());
    }

    private static CompiledTemplate template(String json) {
        return SheetTemplateService.compile(json.replace('\'', '"'));
    }

    private static CompiledTemplate fields(String fields) {
        return template("{'sections': [{'key': 's', 'label': 'S', 'fields': [" + fields + "]}],"
                + "'ranks': {'r': [{'key': 'no', 'label': 'No'}]}}");
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> map(String json) {
        return MAPPER.readValue(json.replace('\'', '"'), Map.class);
    }

    private static Map<String, Object> map(JsonNode json) {
        return map(json.toString());
    }
}
