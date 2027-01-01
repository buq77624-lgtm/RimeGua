package com.local.waylith.port;

import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.view.Window;
import android.graphics.drawable.ColorDrawable;
import static com.local.waylith.port.LauncherUi.*;

/** Palette edits reuse the same window and scroll position. */
final class AppearanceSheet {
    private final Context context;
    private Palette palette;
    private final LinearLayout body;
    private final Dialog dialog;
    private final ScrollView scroll;
    private final LinearLayout panel;
    private int position;

    AppearanceSheet(Context context, Palette palette) {
        this.context = context;
        this.palette = palette;
        body = new LinearLayout(context);
        body.setOrientation(LinearLayout.VERTICAL);
        dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        panel = new LinearLayout(context);
        panel.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(context,16);
        panel.setPadding(pad,pad,pad,pad);
        scroll = new ScrollView(context) {
            @Override protected void onMeasure(int width,int height) {
                int limit = (int)(getResources().getDisplayMetrics().heightPixels * .62f);
                super.onMeasure(width,MeasureSpec.makeMeasureSpec(limit,MeasureSpec.AT_MOST));
            }
        };
        scroll.addView(body);
        dialog.setContentView(panel);
        dialog.getWindow().setBackgroundDrawable(new ColorDrawable(0));
    }

    void begin(Palette next) {
        position = dialog.isShowing() ? scroll.getScrollY() : 0;
        palette = next;
        body.removeAllViews();
        panel.removeAllViews();
        panel.setBackground(roundRect(context,next.card | 0xff000000,next.cardBorder,20));
        LinearLayout header = row(context);
        header.addView(text(context,"外观与动画",18,next.label,true),new LinearLayout.LayoutParams(0,-2,1));
        header.addView(tintedButton(context,next,"完成",v -> dialog.dismiss()));
        panel.addView(header);
        panel.addView(vGap(context,12));
        panel.addView(scroll);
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
                    style.onSelect(value);
                }));
        body.addView(vGap(context, 14));
        heading("明暗模式 · 每个风格单独记忆");
        String current = palette.dark ? "dark" : "light";
        body.addView(segmentedControl(context, palette, new String[]{"浅色", "深色"},
                new String[]{"light", "dark"}, current, true, value -> {
                    if (current.equals(value)) return;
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
                    refresh.run();
                })));
        LinearLayout actions = row(context);
        actions.addView(neutralButton(context, palette, "样式", v -> open(style)));
        actions.addView(hGap(context, 5));
        actions.addView(neutralButton(context, palette, "文案", v -> open(editText)));
        actions.addView(hGap(context, 5));
        actions.addView(tintedButton(context, palette, "预览", v -> open(preview)));
        body.addView(actions);
    }

    void close() { dialog.dismiss(); }

    void show() {
        if (!dialog.isShowing()) {
            dialog.show();
            dialog.getWindow().setLayout(dialogWidthPx(context,440),-2);
            animateSheetEnter(panel);
        } else ThemeTransition.fade(body);
        scroll.post(() -> scroll.scrollTo(0,position));
    }
}
