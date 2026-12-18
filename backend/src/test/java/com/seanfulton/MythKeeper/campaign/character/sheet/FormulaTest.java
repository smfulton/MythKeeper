package com.seanfulton.MythKeeper.campaign.character.sheet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.seanfulton.MythKeeper.campaign.character.sheet.engine.Formula;
import com.seanfulton.MythKeeper.campaign.character.sheet.engine.Formula.InvalidFormulaException;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** formula.test.ts runs the same cases. */
class FormulaTest {

    private final JsonNode cases = load();

    @Test
    void sharedCases_giveTheSameResultAsInThePage() {
        JsonNode values = cases.get("values");
        for (JsonNode test : cases.get("results")) {
            String text = test.get(0).asString();
            Double expected = number(test.get(1));
            assertEquals(expected, Formula.parse(text).evaluate(name -> number(values.get(name))), text);
        }
    }

    @Test
    void sharedCases_invalidFormulasAreRefused() {
        for (JsonNode text : cases.get("invalid")) {
            assertThrows(InvalidFormulaException.class, () -> Formula.parse(text.asString()), text.asString());
        }
    }

    @Test
    void limits_lengthPartsAndBrackets() {
        assertEquals(1.0, Formula.parse("(".repeat(39) + "1" + ")".repeat(39)).evaluate(name -> null));
        for (String text : List.of("(".repeat(40) + "1" + ")".repeat(40), "-".repeat(41) + "1",
                "1" + "+1".repeat(100), "1 ".repeat(1) + " ".repeat(500) + "+ 1")) {
            assertThrows(InvalidFormulaException.class, () -> Formula.parse(text), text);
        }
    }

    @Test
    void names_listsWhatItUses() {
        assertEquals(Set.of("a", "b_2"), Formula.parse("@a + if(@b_2, @a, 1)").names());
    }

    private static Double number(JsonNode node) {
        return node == null || node.isNull() ? null : Double.valueOf(node.asDouble());
    }

    private static JsonNode load() {
        try (var in = FormulaTest.class.getResourceAsStream("/sheet/formula-cases.json")) {
            return JsonMapper.builder().build().readTree(in);
        } catch (IOException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
