package com.local.waylith.port;

/** Theme identifiers and the labels used by the launcher appearance controls. */
final class ThemeLabels {
    private ThemeLabels() {}

    static String normalize(String style)
    {
        if ("gemini".equals(style)) return "gemini";
        if ("ba".equals(style)) return "ba";
        return "default";
    }

    static String styleLabel(String style, boolean dark)
    {
        if ("gemini".equals(style)) return "双子星";
        if ("ba".equals(style)) return dark ? "夏莱 · 普拉娜" : "夏莱 · 阿罗娜";
        return "默认极简";
    }

    static String backgroundLabel(String preset, boolean dark)
    {
        if ("arona_sky".equals(preset)) return "阿罗娜 · 晴空蚀刻";
        if ("plana_night".equals(preset)) return "普拉娜 · 深夜绯环";
        if ("schale_duo".equals(preset)) return "夏莱 · 双人蚀刻";
        if ("custom".equals(preset)) return "自定义壁纸";
        if ("vector".equals(preset)) return "纯净矢量背景（无背景图）";
        return dark ? "自动跟随（普拉娜夜幕）" : "自动跟随（阿罗娜晴空）";
    }

    static String splashLabel(String style)
    {
        if (LaunchSplashOverlay.STYLE_SCHALE_SHITTIM.equals(style)) return "夏莱 · 什亭之匣";
        if (LaunchSplashOverlay.STYLE_ORBITAL_DROP.equals(style)) return "轨道空投 · 坠落信标";
        if (LaunchSplashOverlay.STYLE_GEMINI_STARLIGHT.equals(style)) return "双子星 · 异色瞳星芒";
        if (LaunchSplashOverlay.STYLE_GEMINI_DESK.equals(style)) return "双子星 · 深夜写码桌";
        return "默认 · 战术星徽";
    }
}
