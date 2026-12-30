package com.local.waylith.port;

import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.widget.LinearLayout;
import static com.local.waylith.port.LauncherUi.*;

/** One dialog per palette. Changes are applied and the sheet reopened by the activity. */
final class AppearanceSheet {
    private final Context context;
    private final Palette palette;
    private final LinearLayout body;
    private Dialog dialog;

    AppearanceSheet(Context context, Palette palette) {
        this.context = context;
        this.palette = palette;
        body = new LinearLayout(context);
        body.setOrientation(LinearLayout.VERTICAL);
    }

    private void heading(String title) {
        body.addView(text(context, title, 13, palette.secondary, true));
        body.addView(vGap(context, 6));
    }

    void theme(SegmentListener style, SegmentListener mode) {
        heading("界面风格");
        body.addView(segmentedControl(context, palette, new String[]{"极简", "双子星", "夏莱 BA"},
                new String[]{"default", "gemini", "ba"}, palette.uiStyle, true, value -> {
                    if (value.equals(palette.uiStyle)) return;
                    dialog.dismiss();
                    style.onSelect(value);
                }));
        body.addView(vGap(context, 14));
        heading("明暗模式 · 每个风格单独记忆");
        String current = palette.dark ? "dark" : "light";
        body.addView(segmentedControl(context, palette, new String[]{"浅色", "深色"},
                new String[]{"light", "dark"}, current, true, value -> {
                    if (current.equals(value)) return;
                    dialog.dismiss();
                    mode.onSelect(value);
                }));
        body.addView(vGap(context, 12));
    }

    private void open(Runnable action) {
        dialog.dismiss();
        action.run();
    }

    void wallpaper(String preset, Runnable choose) {
        body.addView(settingRow(context, palette, "壁纸与背景", ThemeLabels.backgroundLabel(preset, palette.dark),
                tintedButton(context, palette, "选择", v -> open(choose))));
        body.addView(insetDivider(context, palette));
    }

    void splash(SharedPreferences prefs, Runnable toggle, Runnable refresh,
                Runnable style, Runnable editText, Runnable preview) {
        boolean enabled = prefs.getBoolean("splash_enabled", true);
        String current = prefs.getString("splash_style", LaunchSplashOverlay.STYLE_DEFAULT);
        body.addView(settingRow(context, palette, "启动动画", ThemeLabels.splashLabel(current),
                appleSwitch(context, palette, enabled, () -> {
                    toggle.run();
                    open(refresh);
                })));
        LinearLayout actions = row(context);
        actions.addView(neutralButton(context, palette, "样式", v -> open(style)));
        actions.addView(hGap(context, 5));
        actions.addView(neutralButton(context, palette, "文案", v -> open(editText)));
        actions.addView(hGap(context, 5));
        actions.addView(tintedButton(context, palette, "预览", v -> open(preview)));
        body.addView(actions);
    }

    void show() {
        dialog = showAppleDialog(context, "外观与动画", "", body, "完成", false, null, null, null);
    }
}
