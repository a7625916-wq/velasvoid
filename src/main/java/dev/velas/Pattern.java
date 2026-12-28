package dev.velas;

import java.util.ArrayList;
import java.util.List;

/** Patrón fijo del proyecto: 8 pisos, una vela cada 8 bloques. */
public final class Pattern {
    private static final int[] LONG_START = {0, 1, 2, 3, 4, 5, 6, 7};
    private static final int[] SHORT_START = {0, 4, 7, 5, 2, 6, 1, 3};

    /** Posiciones {largo, corto} contadas desde la esquina 1, en zigzag. */
    public static List<int[]> positions(int floor, int longSize, int shortSize) {
        List<int[]> out = new ArrayList<>();
        boolean reverse = false;
        for (int s = SHORT_START[floor - 1]; s < shortSize; s += 8) {
            List<int[]> row = new ArrayList<>();
            for (int l = LONG_START[floor - 1]; l < longSize; l += 8) row.add(new int[]{l, s});
            for (int i = 0; i < row.size(); i++) out.add(row.get(reverse ? row.size() - 1 - i : i));
            reverse = !reverse;
        }
        return out;
    }
}
