package com.seanfulton.MythKeeper.campaign.map.dto;

import com.seanfulton.MythKeeper.campaign.map.entity.CampaignMap;
import com.seanfulton.MythKeeper.campaign.map.entity.GridDiagonals;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * A map's square grid, in pixels of its picture. {@code distance} and {@code unit} say what one
 * square stands for (5 ft). With {@code snap}, pages drop tokens into squares; the server accepts any place.
 */
public record MapGrid(
        @NotNull @DecimalMin(value = "8", message = "Squares must be at least 8 pixels")
        @DecimalMax(value = "2048", message = "Squares can be at most 2048 pixels") Double cell,
        @NotNull @DecimalMin("-8192") @DecimalMax("8192") Double offsetX,
        @NotNull @DecimalMin("-8192") @DecimalMax("8192") Double offsetY,
        @NotNull Boolean visible,
        @NotNull Boolean snap,
        @NotNull @DecimalMin(value = "0.1", message = "A square must stand for at least 0.1")
        @DecimalMax(value = "100000", message = "A square can stand for at most 100000") Double distance,
        @NotBlank(message = "Unit is required") @Size(max = 10, message = "Unit must be 10 characters or fewer") String unit,
        @NotNull GridDiagonals diagonals
) {

    /** The map's grid, or null when it has none. */
    public static MapGrid of(CampaignMap map) {
        return map.getGridCell() == null ? null : new MapGrid(map.getGridCell(), map.getGridOffsetX(), map.getGridOffsetY(),
                map.isGridVisible(), map.isGridSnap(), map.getGridDistance(), map.getGridUnit(), map.getGridDiagonals());
    }

    /** Puts this grid on the map; offsets are kept within one square. */
    public void applyTo(CampaignMap map) {
        map.setGridCell(cell);
        map.setGridOffsetX(wrap(offsetX, cell));
        map.setGridOffsetY(wrap(offsetY, cell));
        map.setGridVisible(visible);
        map.setGridSnap(snap);
        map.setGridDistance(distance);
        map.setGridUnit(unit.strip());
        map.setGridDiagonals(diagonals);
    }

    private static double wrap(double offset, double cell) {
        double rest = offset % cell;
        return rest < 0 ? rest + cell : rest;
    }
}
