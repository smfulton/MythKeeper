package com.seanfulton.MythKeeper.campaign.map.fog;

import java.util.BitSet;
import java.util.List;

import com.seanfulton.MythKeeper.campaign.map.entity.CampaignMap;

/**
 * The revealed part of a map, as a bitmap laid over its picture: {@link #CELLS} cells along the longer
 * side, whatever grid the map has. Row by row from the top left, eight cells per byte, lowest bit first;
 * a set bit is revealed, and cells past the end of the bytes are hidden.
 */
public final class FogMask {

    /** Part of the stored format: changing it would scramble every saved mask. */
    public static final int CELLS = 512;

    private final double width;
    private final double height;
    private final int cols;
    private final int rows;
    private final BitSet revealed;

    private FogMask(CampaignMap map) {
        width = map.getWidth();
        height = map.getHeight();
        cols = cols(map);
        rows = rows(map);
        revealed = map.getFogRevealed() == null ? new BitSet() : BitSet.valueOf(map.getFogRevealed());
    }

    /** A copy of the map's mask, to change and then {@link #applyTo} the map. */
    public static FogMask of(CampaignMap map) {
        return new FogMask(map);
    }

    public static int cols(CampaignMap map) {
        return cells(map.getWidth(), map.getHeight());
    }

    public static int rows(CampaignMap map) {
        return cells(map.getHeight(), map.getWidth());
    }

    private static int cells(int side, int other) {
        return Math.max(1, (int) Math.round((double) CELLS * side / Math.max(side, other)));
    }

    /** Whether players can see this point (fractions of the picture): always, while the fog is off. */
    public static boolean shows(CampaignMap map, double x, double y) {
        if (!map.isFogEnabled()) {
            return true;
        }
        byte[] bits = map.getFogRevealed();
        if (bits == null) {
            return false;
        }
        int cell = cellAt(y, rows(map)) * cols(map) + cellAt(x, cols(map));
        return cell / 8 < bits.length && (bits[cell / 8] >> (cell % 8) & 1) == 1;
    }

    private static int cellAt(double fraction, int cells) {
        return Math.max(0, Math.min(cells - 1, (int) Math.floor(fraction * cells)));
    }

    public void fill(boolean reveal) {
        revealed.set(0, cols * rows, reveal);
    }

    /** Every cell whose middle is in the rectangle between two corners (fractions of the picture). */
    public void rectangle(FogPoint a, FogPoint b, boolean reveal) {
        int left = firstIn(Math.min(a.x(), b.x()), cols);
        int right = lastIn(Math.max(a.x(), b.x()), cols);
        int top = firstIn(Math.min(a.y(), b.y()), rows);
        int bottom = lastIn(Math.max(a.y(), b.y()), rows);
        for (int row = top; row <= bottom && left <= right; row++) {
            revealed.set(row * cols + left, row * cols + right + 1, reveal);
        }
    }

    /** Every cell whose middle is within {@code radius} (a fraction of the width) of the line drawn. */
    public void brush(List<FogPoint> line, double radius, boolean reveal) {
        // Never so thin that a stroke slips between the cells.
        double reach = Math.max(radius * width, 0.75 * Math.max(width / cols, height / rows));
        for (int i = 0; i < line.size(); i++) {
            stroke(line.get(Math.max(0, i - 1)), line.get(i), reach, reveal);
        }
    }

    private void stroke(FogPoint a, FogPoint b, double reach, boolean reveal) {
        double ax = a.x() * width;
        double ay = a.y() * height;
        double dx = b.x() * width - ax;
        double dy = b.y() * height - ay;
        double length = dx * dx + dy * dy;
        int left = firstIn(Math.min(a.x(), b.x()) - reach / width, cols);
        int right = lastIn(Math.max(a.x(), b.x()) + reach / width, cols);
        int top = firstIn(Math.min(a.y(), b.y()) - reach / height, rows);
        int bottom = lastIn(Math.max(a.y(), b.y()) + reach / height, rows);
        for (int row = top; row <= bottom; row++) {
            double y = (row + 0.5) * height / rows - ay;
            for (int col = left; col <= right; col++) {
                double x = (col + 0.5) * width / cols - ax;
                double along = length == 0 ? 0 : Math.max(0, Math.min(1, (x * dx + y * dy) / length));
                double offX = x - along * dx;
                double offY = y - along * dy;
                if (offX * offX + offY * offY <= reach * reach) {
                    revealed.set(row * cols + col, reveal);
                }
            }
        }
    }

    /** The first cell whose middle is at or after the fraction. */
    private static int firstIn(double fraction, int cells) {
        return Math.max(0, (int) Math.ceil(fraction * cells - 0.5));
    }

    /** The last cell whose middle is at or before the fraction. */
    private static int lastIn(double fraction, int cells) {
        return Math.min(cells - 1, (int) Math.floor(fraction * cells - 0.5));
    }

    public void applyTo(CampaignMap map) {
        map.setFogRevealed(revealed.isEmpty() ? null : revealed.toByteArray());
    }
}
