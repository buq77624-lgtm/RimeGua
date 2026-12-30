package com.local.waylith.port;

import android.content.Context;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

/** One layout pass. The guide targets the button row even when the task pill sits below it. */
final class LauncherHeader {
    private enum Mode { PORTRAIT, LANDSCAPE, COMPACT, WIDE }

    final LinearLayout bar;
    final LinearLayout root;
    private final Mode mode;
    private final Context context;
    private final LauncherUi.Palette pal;

    LauncherHeader(Context context, LauncherUi.Palette pal, boolean portrait, boolean landscape, boolean compact) {
        this.context = context;
        this.pal = pal;
        mode = portrait ? Mode.PORTRAIT : landscape ? Mode.LANDSCAPE : compact ? Mode.COMPACT : Mode.WIDE;
        bar = LauncherUi.row(context);
        if (mode == Mode.PORTRAIT || mode == Mode.COMPACT) {
            root = new LinearLayout(context);
            root.setOrientation(LinearLayout.VERTICAL);
            root.addView(bar);
        } else {
            root = bar;
        }
    }

    private int dp(float size) {
        return LauncherUi.dp(context, size);
    }

    void addBrand(View icon, View title, int sidePx, boolean shortHeight) {
        int top, bottom, gap;
        switch (mode) {
            case PORTRAIT:  top = 6; bottom = 4; gap = 6; break;
            case LANDSCAPE: top = 5; bottom = 4; gap = 8; break;
            case COMPACT:   top = 8; bottom = 6; gap = 8; break;
            default: top = shortHeight ? 8 : 14; bottom = shortHeight ? 6 : 10; gap = 12;
        }
        bar.setPadding(sidePx, dp(top), sidePx, dp(bottom));
        bar.addView(icon);
        bar.addView(LauncherUi.hGap(context, gap));
        bar.addView(title, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f));
    }

    void addTasks(View tasks, int sidePx) {
        boolean stacked = root != bar;
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(stacked ? MATCH_PARENT : WRAP_CONTENT, WRAP_CONTENT);
        if (stacked) {
            lp.leftMargin = lp.rightMargin = sidePx;
            lp.bottomMargin = dp(4);
        } else {
            lp.rightMargin = dp(mode == Mode.LANDSCAPE ? 6 : 8);
        }
        root.addView(tasks, lp);
    }

    private void addBeforeLaunch(TextView button, int gap) {
        bar.addView(button);
        bar.addView(LauncherUi.hGap(context, gap));
    }

    private void smallButton(TextView button, int gap) {
        button.setTextSize(mode == Mode.COMPACT ? 12f : 11.5f);
        int x = dp(mode == Mode.PORTRAIT ? 9 : 10);
        int y = dp(mode == Mode.PORTRAIT ? 6 : mode == Mode.LANDSCAPE ? 5 : 6.5f);
        button.setPadding(x, y, x, y);
        addBeforeLaunch(button, gap);
    }

    void addActions(TextView advanced, TextView theme, TextView launch, boolean narrow, boolean shortHeight,
                    View.OnClickListener more, View.OnClickListener guide, View.OnClickListener logs,
                    View.OnClickListener sources) {
        int x, y;
        if (mode == Mode.WIDE) {
            addBeforeLaunch(advanced, 8);
            addBeforeLaunch(LauncherUi.neutralButton(context, pal, "引导", guide), 8);
            addBeforeLaunch(LauncherUi.neutralButton(context, pal, "日志", logs), 8);
            addBeforeLaunch(LauncherUi.neutralButton(context, pal, "开源", sources), 8);
            addBeforeLaunch(theme, 10);
            x = dp(22);
            y = dp(shortHeight ? 7.5f : 9.5f);
        } else {
            int gap = mode == Mode.PORTRAIT ? 5 : 6;
            smallButton(advanced, gap);
            if (mode == Mode.COMPACT) smallButton(theme, gap);
            smallButton(LauncherUi.neutralButton(context, pal, "更多", more), gap);
            if (mode == Mode.LANDSCAPE) smallButton(theme, gap);
            launch.setTextSize(mode == Mode.COMPACT ? 12.5f : 12f);
            switch (mode) {
                case PORTRAIT: x = dp(11); y = dp(6.5f); break;
                case LANDSCAPE: x = dp(14); y = dp(5.5f); break;
                default: x = dp(narrow ? 12 : 16); y = dp(7);
            }
        }
        launch.setPadding(x, y, x, y);
        bar.addView(launch);
    }
}
