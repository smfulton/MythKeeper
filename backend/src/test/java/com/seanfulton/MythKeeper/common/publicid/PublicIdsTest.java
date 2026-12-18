package com.seanfulton.MythKeeper.common.publicid;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.Test;

class PublicIdsTest {

    @Test
    void alphabet_has58CharactersAndNoLookAlikes() {
        assertEquals(58, PublicIds.ALPHABET.chars().distinct().count());
        assertFalse(PublicIds.ALPHABET.matches(".*[0OIl].*"));
    }

    @Test
    void newIds_areValidAndDontRepeat() {
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < 1_000_000; i++) {
            String id = PublicIds.newId();
            assertTrue(seen.add(id), "repeated id");
            if (i < 1000) {
                assertTrue(PublicIds.isValid(id), id);
            }
        }
    }

    @Test
    void numbersAndOtherText_areNotValid() {
        assertFalse(PublicIds.isValid(null));
        assertFalse(PublicIds.isValid(""));
        assertFalse(PublicIds.isValid("14"));
        assertFalse(PublicIds.isValid("k3x9QvT2mbZ0"));
        assertFalse(PublicIds.isValid("k3x9QvT2mbZpp"));
    }
}
