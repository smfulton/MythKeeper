package com.seanfulton.MythKeeper.campaign.map.drawing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.util.List;

import org.junit.jupiter.api.Test;

/** On a map of 1000 by 500 pixels. */
class DrawingGeometryTest {

    /** 10 pixels thick. */
    private static final double SIZE = 0.01;

    private final DrawingGeometry geometry = new DrawingGeometry(1000, 500);

    private DrawingState erase(DrawingState state, double radius, Double... way) {
        return geometry.erase(state, SIZE, List.of(way), radius);
    }

    private static DrawingState line(Double... points) {
        return DrawingState.of(List.of(List.of(points)), List.of());
    }

    @Test
    void rubbingThroughALine_leavesBothEnds() {
        DrawingState left = erase(line(0.1, 0.5, 0.9, 0.5), 0.02, 0.5, 0.2, 0.5, 0.8);
        assertThat(left.lines()).hasSize(2);
        // 20 pixels of eraser and 5 of the line's own thickness.
        assertThat(left.lines().get(0)).containsExactly(0.1, 0.5, 0.475, 0.5);
        assertThat(left.lines().get(1)).containsExactly(0.525, 0.5, 0.9, 0.5);
    }

    @Test
    void theCornersOfALongLineStay_andSeveralCutsInOneStroke() {
        DrawingState left = erase(line(0.1, 0.1, 0.9, 0.1, 0.9, 0.9, 0.1, 0.9), 0.01, 0.3, 0.0, 0.3, 1.0);
        assertThat(left.lines()).containsExactly(List.of(0.1, 0.1, 0.285, 0.1),
                List.of(0.315, 0.1, 0.9, 0.1, 0.9, 0.9, 0.315, 0.9), List.of(0.285, 0.9, 0.1, 0.9));
    }

    @Test
    void anEnd_aWhole_andADot() {
        assertThat(erase(line(0.1, 0.5, 0.9, 0.5), 0.05, 0.1, 0.5).lines()).singleElement().satisfies(rest -> assertThat(rest.get(0)).isCloseTo(0.155, within(1e-6)));
        assertThat(erase(line(0.4, 0.5, 0.5, 0.5), 0.05, 0.3, 0.5, 0.6, 0.5).isEmpty()).isTrue();
        assertThat(erase(line(0.4, 0.5), 0.05, 0.42, 0.5).isEmpty()).isTrue();
    }

    @Test
    void missing_givesTheSameBack() {
        DrawingState state = new DrawingState(List.of(List.of(0.1, 0.5, 0.9, 0.5), List.of(0.4, 0.1)), List.of(List.of(0.0, 0.0, 0.1, 0.0, 0.1, 0.1)), null, null, null);
        assertThat(erase(state, 0.01, 0.5, 0.9, 0.6, 0.9)).isSameAs(state);
    }

    @Test
    void anArea_isCutInTwo_orGetsAHole() {
        DrawingState square = DrawingState.of(List.of(), List.of(List.of(0.2, 0.2, 0.8, 0.2, 0.8, 0.8, 0.2, 0.8)));
        assertThat(erase(square, 0.02, 0.5, 0.0, 0.5, 1.0).fill()).hasSize(2);
        assertThat(erase(square, 0.02, 0.5, 0.5).fill()).hasSize(2); // its outline and the hole's
        assertThat(erase(square, 0.2, 0.2, 0.3, 0.8, 0.3, 0.8, 0.7, 0.2, 0.7, 0.2, 0.3, 0.5, 0.5).isEmpty()).isTrue();
    }

    @Test
    void aText_goesAsAWhole() {
        DrawingState text = new DrawingState(null, null, "Trap here", 0.2, 0.5);
        assertThat(geometry.erase(text, 0.04, List.of(0.3, 0.5), 0.005).isEmpty()).isTrue();
        assertThat(geometry.erase(text, 0.04, List.of(0.6, 0.5), 0.005)).isSameAs(text);
        assertThat(geometry.erase(text, 0.04, List.of(0.3, 0.7), 0.005)).isSameAs(text);
    }

    @Test
    void inTheFog_onlyThePartsInTheLight() {
        DrawingState state = DrawingState.of(List.of(List.of(0.1, 0.5, 0.9, 0.5), List.of(0.7, 0.1, 0.8, 0.1)), List.of(List.of(0.4, 0.4, 0.6, 0.4, 0.6, 0.6)));
        DrawingState seen = geometry.visible(state, SIZE, (x, y) -> x < 0.5, 0.001);
        assertThat(seen.lines()).singleElement().satisfies(part -> {
            assertThat(part).startsWith(0.1, 0.5).hasSize(4);
            assertThat(part.get(2)).isCloseTo(0.5, within(0.002)).isLessThan(0.5);
        });
        assertThat(seen.fill()).isEmpty();
        assertThat(geometry.visible(state, SIZE, (x, y) -> true, 0.001)).isSameAs(state);
        assertThat(geometry.visible(state, SIZE, (x, y) -> false, 0.001)).isNull();
    }
}
