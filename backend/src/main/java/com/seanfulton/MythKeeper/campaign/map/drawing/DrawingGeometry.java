package com.seanfulton.MythKeeper.campaign.map.drawing;

import java.awt.BasicStroke;
import java.awt.geom.Area;
import java.awt.geom.Path2D;
import java.awt.geom.PathIterator;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.function.BiPredicate;

/**
 * Cuts drawings: where an eraser went over them, and where players can't see them. Works in pixels of the map's
 * picture, since fractions of the width and of the height are different lengths.
 */
final class DrawingGeometry {

    /** Roughly how wide a letter is, against its height. */
    private static final double LETTER = 0.55;

    private final double width;
    private final double height;
    private Area rubbedArea;
    private double[] rubbedPoints;
    private double rubbedReach;

    DrawingGeometry(double width, double height) {
        this.width = width;
        this.height = height;
    }

    /** What is left after an eraser of this radius (a fraction of the width) went along the points; the same object if it missed. */
    DrawingState erase(DrawingState state, double size, List<Double> eraser, double radius) {
        double[] rubbed = pixels(eraser);
        double reach = radius * width;
        if (state.text() != null) {
            // Letters go together: half a word helps nobody.
            double[] line = textLine(state, size);
            return cuts(line[0], line[1], line[2], line[3], rubbed, reach + size * width * 0.35).isEmpty()
                    ? state : DrawingState.of(List.of(), List.of());
        }
        double half = size * width / 2;
        boolean touched = false;
        List<List<Double>> lines = new ArrayList<>();
        for (List<Double> line : state.lines()) {
            List<List<Double>> left = eraseLine(line, rubbed, reach + half, half);
            touched |= left.size() != 1 || left.getFirst() != line;
            lines.addAll(left);
        }
        List<List<Double>> fill = state.fill();
        if (!fill.isEmpty()) {
            Area area = area(fill);
            Area gone = rubbed(rubbed, reach);
            if (area.intersects(gone.getBounds2D())) {
                Area common = new Area(area);
                common.intersect(gone);
                if (!common.isEmpty()) {
                    area.subtract(gone);
                    fill = rings(area);
                    touched = true;
                }
            }
        }
        return touched ? DrawingState.of(lines, fill) : state;
    }

    /** The same for every drawing that one stroke of the eraser meets. */
    private Area rubbed(double[] points, double reach) {
        if (rubbedArea == null || rubbedReach != reach || !Arrays.equals(rubbedPoints, points)) {
            rubbedArea = new Area(new BasicStroke((float) (2 * reach), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND).createStrokedShape(path(points)));
            rubbedPoints = points;
            rubbedReach = reach;
        }
        return rubbedArea;
    }

    /** The parts of a drawing at places that are shown; null when there are none. */
    DrawingState visible(DrawingState state, double size, BiPredicate<Double, Double> shown, double step) {
        if (state.text() != null) {
            double[] line = textLine(state, size);
            for (int i = 0; i <= 20; i++) {
                if (!shown.test(Math.min(1, (line[0] + (line[2] - line[0]) * i / 20) / width), state.y())) {
                    return null;
                }
            }
            return state;
        }
        List<List<Double>> lines = new ArrayList<>();
        boolean whole = true;
        for (List<Double> line : state.lines()) {
            List<List<Double>> seen = visibleParts(line, shown, step * width);
            whole &= seen.size() == 1 && seen.getFirst() == line;
            lines.addAll(seen);
        }
        // Half a fill would tell the shape of the rest.
        boolean filled = state.fill().stream().allMatch(ring -> {
            List<Double> closed = new ArrayList<>(ring);
            closed.addAll(ring.subList(0, 2));
            List<List<Double>> seen = visibleParts(closed, shown, step * width);
            return seen.size() == 1 && seen.getFirst() == closed;
        });
        if (whole && filled) {
            return state;
        }
        DrawingState seen = DrawingState.of(lines, filled ? state.fill() : List.of());
        return seen.isEmpty() ? null : seen;
    }

    // --- Lines ---

    private List<List<Double>> eraseLine(List<Double> line, double[] eraser, double reach, double half) {
        double[] points = pixels(line);
        List<List<Double>> pieces = new ArrayList<>();
        List<Double> piece = new ArrayList<>();
        boolean touched = false;
        int segments = Math.max(1, points.length / 2 - 1);
        for (int i = 0; i < segments; i++) {
            double ax = points[2 * i];
            double ay = points[2 * i + 1];
            int end = Math.min(points.length / 2 - 1, i + 1);
            double bx = points[2 * end];
            double by = points[2 * end + 1];
            double from = 0;
            for (double[] cut : cuts(ax, ay, bx, by, eraser, reach)) {
                touched = true;
                if (cut[0] > from || cut[0] == from && !piece.isEmpty()) {
                    begin(piece, ax, ay, bx, by, from);
                    add(piece, ax, ay, bx, by, cut[0]);
                }
                flush(pieces, piece, half);
                from = cut[1];
            }
            if (from < 1) {
                begin(piece, ax, ay, bx, by, from);
                add(piece, ax, ay, bx, by, 1);
            }
        }
        flush(pieces, piece, half);
        return touched ? pieces : List.of(line);
    }

    private void begin(List<Double> piece, double ax, double ay, double bx, double by, double t) {
        if (piece.isEmpty()) {
            add(piece, ax, ay, bx, by, t);
        }
    }

    private void add(List<Double> piece, double ax, double ay, double bx, double by, double t) {
        double x = round((ax + (bx - ax) * t) / width);
        double y = round((ay + (by - ay) * t) / height);
        int last = piece.size();
        if (last >= 2 && piece.get(last - 2) == x && piece.get(last - 1) == y) {
            return;
        }
        piece.add(x);
        piece.add(y);
    }

    /** Keeps a piece, unless it is only a crumb. */
    private void flush(List<List<Double>> pieces, List<Double> piece, double half) {
        double length = 0;
        for (int i = 2; i < piece.size(); i += 2) {
            length += Math.hypot((piece.get(i) - piece.get(i - 2)) * width, (piece.get(i + 1) - piece.get(i - 1)) * height);
        }
        if (length > half * 0.5) {
            pieces.add(List.copyOf(piece));
        }
        piece.clear();
    }

    /** The parts (0..1) of a line within reach of the eraser's way, in order and apart from each other. */
    private static List<double[]> cuts(double ax, double ay, double bx, double by, double[] eraser, double reach) {
        List<double[]> found = new ArrayList<>();
        for (int i = 0; i < Math.max(2, eraser.length - 2); i += 2) {
            int next = Math.min(eraser.length - 2, i + 2);
            double px = eraser[i];
            double py = eraser[i + 1];
            double qx = eraser[next];
            double qy = eraser[next + 1];
            if (Math.max(ax, bx) < Math.min(px, qx) - reach || Math.min(ax, bx) > Math.max(px, qx) + reach
                    || Math.max(ay, by) < Math.min(py, qy) - reach || Math.min(ay, by) > Math.max(py, qy) + reach) {
                continue;
            }
            double[] cut = capsule(ax, ay, bx - ax, by - ay, px, py, qx, qy, reach);
            if (cut != null) {
                found.add(cut);
            }
        }
        found.sort(Comparator.comparingDouble(cut -> cut[0]));
        List<double[]> joined = new ArrayList<>();
        for (double[] cut : found) {
            if (!joined.isEmpty() && cut[0] <= joined.getLast()[1]) {
                joined.getLast()[1] = Math.max(joined.getLast()[1], cut[1]);
            } else {
                joined.add(cut);
            }
        }
        return joined;
    }

    /** Where a line is within reach of the line from p to q. That shape is convex, so it is one stretch, or null. */
    private static double[] capsule(double ax, double ay, double dx, double dy, double px, double py, double qx, double qy, double reach) {
        double[] range = {Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY};
        disc(range, ax - px, ay - py, dx, dy, reach);
        disc(range, ax - qx, ay - qy, dx, dy, reach);
        double length = Math.hypot(qx - px, qy - py);
        if (length > 0) {
            double ux = (qx - px) / length;
            double uy = (qy - py) / length;
            double[] inside = {Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY};
            between(inside, (ax - px) * ux + (ay - py) * uy, dx * ux + dy * uy, 0, length);
            between(inside, (ax - px) * uy - (ay - py) * ux, dx * uy - dy * ux, -reach, reach);
            if (inside[0] <= inside[1]) {
                widen(range, inside[0], inside[1]);
            }
        }
        double from = Math.max(0, range[0]);
        double to = Math.min(1, range[1]);
        return from <= to ? new double[] {from, to} : null;
    }

    private static void disc(double[] range, double x, double y, double dx, double dy, double reach) {
        double a = dx * dx + dy * dy;
        double c = x * x + y * y - reach * reach;
        if (a == 0) {
            if (c <= 0) {
                widen(range, 0, 1);
            }
            return;
        }
        double b = x * dx + y * dy;
        double root = b * b - a * c;
        if (root >= 0) {
            widen(range, (-b - Math.sqrt(root)) / a, (-b + Math.sqrt(root)) / a);
        }
    }

    /** Narrows a stretch to where start + t * change is between low and high. */
    private static void between(double[] range, double start, double change, double low, double high) {
        if (change == 0) {
            if (start < low || start > high) {
                range[0] = Double.POSITIVE_INFINITY;
            }
            return;
        }
        double one = (low - start) / change;
        double other = (high - start) / change;
        range[0] = Math.max(range[0], Math.min(one, other));
        range[1] = Math.min(range[1], Math.max(one, other));
    }

    private static void widen(double[] range, double from, double to) {
        range[0] = Math.min(range[0], from);
        range[1] = Math.max(range[1], to);
    }

    private List<List<Double>> visibleParts(List<Double> line, BiPredicate<Double, Double> shown, double step) {
        List<List<Double>> parts = new ArrayList<>();
        List<Double> part = new ArrayList<>();
        boolean whole = true;
        double[] points = pixels(line);
        int last = points.length / 2 - 1;
        double[] seen = null;
        for (int i = 0; i <= last; i++) {
            int before = Math.max(0, i - 1);
            double ax = points[2 * before];
            double ay = points[2 * before + 1];
            double bx = points[2 * i];
            double by = points[2 * i + 1];
            int steps = i == 0 ? 1 : (int) Math.max(1, Math.ceil(Math.hypot(bx - ax, by - ay) / step));
            for (int k = 1; k <= steps; k++) {
                double t = (double) k / steps;
                if (shown.test((ax + (bx - ax) * t) / width, (ay + (by - ay) * t) / height)) {
                    if (part.isEmpty() || k == steps) {
                        add(part, ax, ay, bx, by, t);
                    }
                    seen = new double[] {ax, ay, bx, by, t};
                } else {
                    whole = false;
                    end(parts, part, seen);
                }
            }
        }
        end(parts, part, seen);
        return whole ? List.of(line) : parts;
    }

    private void end(List<List<Double>> parts, List<Double> part, double[] seen) {
        if (!part.isEmpty()) {
            add(part, seen[0], seen[1], seen[2], seen[3], seen[4]);
            parts.add(List.copyOf(part));
            part.clear();
        }
    }

    // --- Fills and text ---

    private Area area(List<List<Double>> rings) {
        Path2D path = new Path2D.Double(Path2D.WIND_EVEN_ODD);
        for (List<Double> ring : rings) {
            path.append(path(pixels(ring)), false);
            path.closePath();
        }
        return new Area(path);
    }

    private static Path2D path(double[] points) {
        Path2D path = new Path2D.Double();
        path.moveTo(points[0], points[1]);
        for (int i = 2; i < points.length; i += 2) {
            path.lineTo(points[i], points[i + 1]);
        }
        if (points.length == 2) {
            path.lineTo(points[0], points[1]);
        }
        return path;
    }

    private List<List<Double>> rings(Area area) {
        List<List<Double>> rings = new ArrayList<>();
        List<Double> ring = new ArrayList<>();
        double[] at = new double[6];
        for (PathIterator it = area.getPathIterator(null, width / 4000); !it.isDone(); it.next()) {
            switch (it.currentSegment(at)) {
                case PathIterator.SEG_MOVETO -> {
                    keep(rings, ring);
                    add(ring, at[0], at[1], at[0], at[1], 0);
                }
                case PathIterator.SEG_LINETO -> add(ring, at[0], at[1], at[0], at[1], 0);
                default -> { }
            }
        }
        keep(rings, ring);
        return rings;
    }

    private void keep(List<List<Double>> rings, List<Double> ring) {
        double twice = 0;
        for (int i = 0; i < ring.size(); i += 2) {
            int next = (i + 2) % ring.size();
            twice += ring.get(i) * ring.get(next + 1) - ring.get(next) * ring.get(i + 1);
        }
        // Not the slivers.
        if (ring.size() >= 6 && Math.abs(twice) / 2 * width * height > Math.pow(width / 1000, 2)) {
            rings.add(List.copyOf(ring));
        }
        ring.clear();
    }

    /** From the first letter to about the last. */
    private double[] textLine(DrawingState state, double size) {
        double x = state.x() * width;
        double y = state.y() * height;
        return new double[] {x, y, x + state.text().length() * size * width * LETTER, y};
    }

    private double[] pixels(List<Double> line) {
        double[] points = new double[line.size()];
        for (int i = 0; i < points.length; i++) {
            points[i] = line.get(i) * (i % 2 == 0 ? width : height);
        }
        return points;
    }

    /** A tenth of a pixel on the largest map; more would only make the saved text longer. */
    static double round(double fraction) {
        return Math.round(Math.max(0, Math.min(1, fraction)) * 100_000) / 100_000.0;
    }
}
