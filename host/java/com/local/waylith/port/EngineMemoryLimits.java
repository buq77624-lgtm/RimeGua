package com.local.waylith.port;

/** Shared rules for the memory picker and its selection callbacks. No file or service access. */
final class EngineMemoryLimits {
    enum Choice {
        QUALITY(AdvancedOptions.ASTC_QUALITY, "astcQuality"),
        THREADS(AdvancedOptions.ASTC_THREADS, "astcThreads"),
        CACHE(AdvancedOptions.ASTC_CACHE, "astcCacheMB"),
        SWAP(AdvancedOptions.TRIM_SWAP, "trimSwapLimit"),
        COLD(AdvancedOptions.COLD_TEXTURE, "coldTextureMinutes"),
        POOL(AdvancedOptions.TEMPORARIES, "keepTemporaries"),
        VRAM(AdvancedOptions.VRAM, null); // Separate budget file, never a mobile.txt key.

        final AdvancedOptions options;
        final String key;

        Choice(AdvancedOptions options, String key) {
            this.options = options;
            this.key = key;
        }
    }

    final boolean dimensity, snapdragon;
    private final long initialRamMb;

    EngineMemoryLimits(boolean dimensityLocked, boolean snapdragonLocked, long ramMb) {
        dimensity = dimensityLocked;
        snapdragon = snapdragonLocked;
        initialRamMb = ramMb;
    }

    boolean guarded() { return dimensity || snapdragon; }

    boolean[] blocked(Choice choice) {
        // These use a full-row shield on Snapdragon. Cache has no per-value restrictions.
        if (choice == Choice.CACHE || (snapdragon && (choice == Choice.QUALITY || choice == Choice.THREADS)))
            return null;
        String[] values = choice.options.values();
        boolean[] mask = new boolean[values.length];
        for (int i = 0; i < values.length; i++)
            mask[i] = reason(choice, values[i], initialRamMb) != null;
        return mask;
    }

    private static boolean above(String value, int limit) {
        try { return Integer.parseInt(value) > limit; }
        catch (NumberFormatException ignored) { return false; }
    }

    // Keep the original budget decision tied to the RAM snapshot shown to the user.
    // Swap, texture expiry and the temporary pool recheck RAM at click time.
    String reason(Choice choice, String value, long currentRamMb) {
        if (!guarded()) return null;
        long ram = choice == Choice.VRAM ? initialRamMb : currentRamMb;
        boolean low = ram > 0 && ram <= 8500;
        switch (choice) {
            case QUALITY:
                return dimensity && "98".equals(value) ? "98 档极慢易退回 4 倍 RGBA" : null;
            case THREADS:
                return dimensity && "4".equals(value) ? "4 核转码易抢核爆内存" : null;
            case SWAP:
                int limit = low ? 256 : 512;
                return above(value, limit) ? "Swap 上限 " + limit + "M 防假死" : null;
            case COLD:
                if ("0".equals(value))
                    return snapdragon ? "禁关冷贴图卸载防杀后台" : "禁关冷贴图卸载防显存溢出";
                return low && !"4".equals(value) ? "8G 以下锁定 4 分钟" : null;
            case POOL:
                int capacity = low ? 16 : snapdragon && ram > 12800 ? 64 : 32;
                return above(value, capacity) ? "临时池上限 " + capacity + " 防爆 Swap" : null;
            case VRAM:
                if (low && "4096".equals(value)) return "8G 以下自动限制 ≤3G，禁强设 4G";
                if (!AdvancedOptions.isRelaxedBudget(value)) return null;
                if (dimensity) return "显存预算封顶 ≤4G 防强杀";
                if ("0".equals(value)) return "禁设「不限」防系统看门狗强杀";
                return ram <= 12800 ? "12G 以下限 ≤4G，16G+ 可放宽" : null;
            default:
                return null;
        }
    }
}
