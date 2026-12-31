package com.local.waylith.port;

/** Unrounded dp dimensions for one root layout pass. Never retained across configuration changes. */
final class LauncherViewport {
    static final float PHONE_MAX_DP = 600f;
    static final float COMPACT_MAX_DP = 720f;
    static final float NARROW_MAX_DP = 460f;
    static final float SHORT_MAX_DP = 480f;

    final boolean phone, portrait, landscape, compact, narrow, shortHeight;
    final boolean separateProgress, actionIcons;
    final float sideMargin;

    LauncherViewport(float width, float height) {
        phone = Math.min(width, height) < PHONE_MAX_DP;
        portrait = phone && width < height;
        landscape = phone && width >= height;
        compact = width < COMPACT_MAX_DP;
        narrow = width < NARROW_MAX_DP;
        shortHeight = height < SHORT_MAX_DP;
        separateProgress = portrait || compact || width < 820f;
        actionIcons = width >= 400f;
        sideMargin = margin(width, phone);
    }

    static float margin(float width, boolean phone) {
        if (phone) return 14f;
        if (width >= 840f) return 28f;
        return width >= 600f ? 18f : 12f;
    }
}
