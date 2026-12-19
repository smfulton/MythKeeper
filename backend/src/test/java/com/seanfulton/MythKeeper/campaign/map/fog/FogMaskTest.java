package com.seanfulton.MythKeeper.campaign.map.fog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Base64;
import java.util.List;
import java.util.function.Consumer;

import org.junit.jupiter.api.Test;

import com.seanfulton.MythKeeper.campaign.map.entity.CampaignMap;

class FogMaskTest {

    private final CampaignMap map = map(1024, 512);

    @Test
    void withoutFog_everythingShows_andNothingIsToldOfTheMask() {
        change(mask -> mask.rectangle(at(0, 0), at(0.5, 0.5), true));
        map.setFogEnabled(false);
        assertTrue(FogMask.shows(map, 0.9, 0.9));
        assertNull(MapFog.of(map).revealed());
    }

    @Test
    void newFog_hidesEverything_toTheEdges() {
        for (double[] point : new double[][] {{0, 0}, {1, 1}, {0.5, 0.5}, {3, -2}}) {
            assertFalse(FogMask.shows(map, point[0], point[1]));
        }
        assertEquals("", MapFog.of(map).revealed());
    }

    @Test
    void aRectangle_revealsItsInside_fromAnyCorner_andCanBeHiddenAgain() {
        change(mask -> mask.rectangle(at(0.5, 0.75), at(0.25, 0.25), true));
        assertTrue(FogMask.shows(map, 0.26, 0.26));
        assertTrue(FogMask.shows(map, 0.49, 0.74));
        for (double[] point : new double[][] {{0.24, 0.5}, {0.51, 0.5}, {0.4, 0.24}, {0.4, 0.76}}) {
            assertFalse(FogMask.shows(map, point[0], point[1]));
        }

        change(mask -> mask.rectangle(at(0.3, 0.3), at(0.4, 0.4), false));
        assertFalse(FogMask.shows(map, 0.35, 0.35));
        assertTrue(FogMask.shows(map, 0.45, 0.35));
    }

    @Test
    void aBrush_isRoundInPixels_andFollowsTheLine() {
        change(mask -> mask.brush(List.of(at(0.2, 0.5), at(0.8, 0.5)), 0.1, true)); // 102 of 1024 px
        assertTrue(FogMask.shows(map, 0.5, 0.5 + 100 / 512.0));
        assertFalse(FogMask.shows(map, 0.5, 0.5 + 106 / 512.0));
        assertTrue(FogMask.shows(map, 0.2 - 100 / 1024.0, 0.5));
        assertFalse(FogMask.shows(map, 0.2 - 106 / 1024.0, 0.5));
        assertFalse(FogMask.shows(map, 0.11, 0.5 + 90 / 512.0), "the ends are round");
    }

    @Test
    void theThinnestBrush_neverSlipsBetweenCells() {
        change(mask -> mask.brush(List.of(at(0.5, 0.5)), 0.001, true));
        assertTrue(FogMask.shows(map, 0.5, 0.5));
    }

    @Test
    void fill_revealsOrHidesAll() {
        change(mask -> mask.fill(true));
        assertTrue(FogMask.shows(map, 0, 0) && FogMask.shows(map, 1, 1));
        change(mask -> mask.fill(false));
        assertFalse(FogMask.shows(map, 0.5, 0.5));
        assertNull(map.getFogRevealed());
    }

    @Test
    void theFormat_isWhatThePageReads() {
        MapFog fog = MapFog.of(map);
        assertEquals(512, fog.cols());
        assertEquals(256, fog.rows());
        // Cells 1 and 2 of the second row: bits 513 and 514.
        change(mask -> mask.rectangle(at(1 / 512.0, 1 / 256.0), at(3 / 512.0, 2 / 256.0), true));
        byte[] bits = Base64.getDecoder().decode(MapFog.of(map).revealed());
        assertEquals(65, bits.length);
        assertEquals(0b110, bits[64]);
        assertEquals(1, MapFog.of(map(8192, 1)).rows());
    }

    private void change(Consumer<FogMask> change) {
        FogMask mask = FogMask.of(map);
        change.accept(mask);
        mask.applyTo(map);
    }

    private static FogPoint at(double x, double y) {
        return new FogPoint(x, y);
    }

    private static CampaignMap map(int width, int height) {
        CampaignMap map = new CampaignMap();
        map.setWidth(width);
        map.setHeight(height);
        map.setFogEnabled(true);
        return map;
    }
}
