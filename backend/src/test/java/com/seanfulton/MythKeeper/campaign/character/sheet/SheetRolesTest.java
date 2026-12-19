package com.seanfulton.MythKeeper.campaign.character.sheet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.seanfulton.MythKeeper.campaign.character.sheet.engine.CompiledTemplate;
import com.seanfulton.MythKeeper.campaign.character.sheet.engine.SheetRoles;
import com.seanfulton.MythKeeper.campaign.character.sheet.service.SheetTemplateService;

/** The roles on a made-up game that has nothing in common with 5th Edition. */
class SheetRolesTest {

    private static final CompiledTemplate GAME = SheetTemplateService.compile("""
            {'sections': [{'key': 's', 'label': 'S', 'fields': [
                {'key': 'grit', 'type': 'NUMBER', 'label': 'Grit'},
                {'key': 'health', 'type': 'RESOURCE', 'label': 'Health', 'maxFormula': '@grit * 2'},
                {'key': 'dodge', 'type': 'NUMBER', 'label': 'Dodge', 'default': 4},
                {'key': 'troubles', 'type': 'LIST', 'label': 'Troubles', 'play': true, 'columns': [
                    {'key': 'what', 'type': 'TEXT', 'label': 'What'},
                    {'key': 'turns', 'type': 'NUMBER', 'label': 'Turns', 'play': true, 'min': 0}]}]}],
             'roles': {'hp': 'health', 'defense': 'dodge',
                'conditions': {'list': 'troubles', 'name': 'what', 'rounds': 'turns'}}}""".replace('\'', '"'));

    private static SheetRoles roles(Map<String, Object> values) {
        return new SheetRoles(GAME, values);
    }

    @Test
    void hpAndDefense_comeFromTheFieldsTheTemplateNames() {
        SheetRoles roles = roles(Map.of("grit", 6, "health", Map.of("current", 5), "dodge", 7));
        assertEquals(5.0, roles.hp().current());
        assertEquals(12.0, roles.hp().max());
        assertNull(roles.hp().buffer());
        assertEquals(new SheetRoles.Amount("Dodge", 7.0), roles.defense());

        SheetRoles empty = roles(Map.of());
        assertNull(empty.hp().current(), "not filled in is not 0");
        assertEquals(4.0, empty.defense().value());
        assertFalse(empty.conditionsArePublic());
    }

    @Test
    void endTurn_takesARound_andRemovesWhatRanOut() {
        Map<String, Object> values = new LinkedHashMap<>(Map.of("troubles", List.of(
                Map.of("what", "Lost", "turns", 1), Map.of("what", "Cold"), Map.of("turns", 5),
                Map.of("what", "Wet", "turns", 3), Map.of("what", "Cold"), Map.of("what", "Late", "turns", 0))));
        SheetRoles roles = roles(values);
        assertEquals(List.of("Lost (1)", "Cold", "Wet (3)", "Late (0)"), roles.conditionNames());

        assertTrue(roles.endTurn());
        assertEquals(List.of("Cold", "Wet (2)"), roles.conditionNames());
        assertEquals(4, roles.conditionRows().size());

        values.put("troubles", List.of(Map.of("what", "Cold")));
        assertFalse(roles.endTurn());
    }

    @Test
    void aTemplateWithoutRoles_hasNone() {
        SheetRoles roles = new SheetRoles(SheetTemplateService.compile(
                "{\"sections\": [{\"key\": \"s\", \"label\": \"S\", \"fields\": [{\"key\": \"hp\", \"type\": \"NUMBER\", \"label\": \"HP\"}]}]}"),
                Map.of("hp", 3));
        assertFalse(roles.hasHp());
        assertFalse(roles.hasConditions());
        assertNull(roles.hp());
        assertNull(roles.defense());
    }
}
