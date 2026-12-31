package com.local.waylith.port;

import com.local.waylith.port.EngineMemoryLimits.Choice;
import java.util.Arrays;

public final class EngineMemoryLimitsTest {
    private static void mask(EngineMemoryLimits limits, long ram, Choice choice, boolean... expected) {
        boolean[] actual = limits.blocked(choice);
        if (!Arrays.equals(actual, expected)) throw new AssertionError(choice + " " + Arrays.toString(actual));
        String[] values = choice.options.values();
        for (int i = 0; i < values.length; i++) {
            if (actual[i] != (limits.reason(choice, values[i], ram) != null))
                throw new AssertionError("mask/callback mismatch " + choice + " " + values[i]);
        }
    }

    public static void main(String[] args) {
        for (long mb : new long[]{0, 8192, 8500, 8501, 12800, 12801, 16384}) {
            boolean low = mb > 0 && mb <= 8500;
            EngineMemoryLimits unlocked = new EngineMemoryLimits(false, false, mb);
            for (Choice c : Choice.values()) {
                for (String v : c.options.values())
                    if (unlocked.reason(c, v, mb) != null) throw new AssertionError("unlocked " + c);
            }
            for (boolean snapdragon : new boolean[]{true, false}) {
                EngineMemoryLimits guard = new EngineMemoryLimits(!snapdragon, snapdragon, mb);
                boolean large = snapdragon && mb > 12800;
                mask(guard, mb, Choice.SWAP, false, low, true);
                mask(guard, mb, Choice.COLD, true, false, low, low);
                mask(guard, mb, Choice.POOL, false, low, !large);
                mask(guard, mb, Choice.VRAM, false, low, !large, !large, true);
                if (!snapdragon) {
                    mask(guard, mb, Choice.QUALITY, false, false, false, true);
                    mask(guard, mb, Choice.THREADS, false, false, true);
                } else if (guard.blocked(Choice.QUALITY) != null || guard.blocked(Choice.THREADS) != null) {
                    throw new AssertionError("Snapdragon uses whole-row shields");
                }
                if (guard.blocked(Choice.CACHE) != null) throw new AssertionError("cache");
            }
        }
        EngineMemoryLimits shown = new EngineMemoryLimits(false, true, 16384);
        if (shown.reason(Choice.VRAM, "6144", 8192) != null ||
                shown.reason(Choice.SWAP, "512", 8192) == null ||
                shown.reason(Choice.POOL, "32", 8192) == null ||
                shown.reason(Choice.COLD, "10", 8192) == null)
            throw new AssertionError("render-time vs click-time RAM");
        System.out.println("PASS memory guard boundaries, value masks, unlocked controls and RAM changes");
    }
}
