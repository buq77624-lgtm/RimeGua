package com.local.waylith.port;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Shared mode selector. Only the persistent browser keeps button references for live updates. */
final class FileToolbar {
    private final Context context;
    private final LauncherUi.Palette pal;
    private final LinearLayout bar;
    private final boolean stacked;
    private final boolean live;

    static String[] labels(boolean portrait) {
        return portrait ? new String[]{"文件", "备份", "贴图", "快捷"}
                        : new String[]{"文件浏览", "备份查看", "贴图优化", "快捷查看"};
    }

    static String[] modes() {
        return new String[]{"browse", "backups", "tex", "quick"};
    }

    FileToolbar(Context c, LauncherUi.Palette p, boolean portrait, boolean compact, boolean shortHeight,
                boolean live, String selected, LauncherUi.SegmentListener select) {
        context = c;
        pal = p;
        this.live = live;
        stacked = portrait || compact;
        bar = new LinearLayout(c);
        bar.setOrientation(stacked ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        if (compact && !live) bar.setVisibility(View.GONE);
        if (!stacked) bar.setGravity(Gravity.CENTER_VERTICAL);
        int top = LauncherUi.dp(c, live ? (shortHeight ? 6 : 9) : (stacked ? 10 : 12));
        int left = stacked ? 12 : (live ? 14 : 16);
        bar.setPadding(LauncherUi.dp(c, left), top, LauncherUi.dp(c, stacked ? 12 : 14), top);
        if (!compact) bar.addView(LauncherUi.segmentedControl(c, p, labels(portrait), modes(), selected, stacked, select));
        if (!stacked) bar.addView(LauncherUi.flexSpacer(c));
    }

    static final class Buttons {
        final TextView multi, up, open;
        Buttons(TextView multi, TextView up, TextView open) {
            this.multi = multi;
            this.up = up;
            this.open = open;
        }
    }

    Buttons addActions(boolean selecting, View.OnClickListener toggle, View.OnClickListener up,
                       View.OnClickListener open) {
        LinearLayout row = LauncherUi.row(context);
        row.setGravity(Gravity.CENTER_VERTICAL | (live ? 0 : (stacked ? Gravity.START : Gravity.END)));
        TextView multi = selecting ? LauncherUi.tintedButton(context, pal, "退出多选", toggle)
                : LauncherUi.neutralButton(context, pal, "多选", toggle);
        TextView parent = up == null ? null : LauncherUi.neutralButton(context, pal, "上级", up);
        TextView system = open == null ? null : LauncherUi.tintedButton(context, pal, "系统打开", open);
        add(row, multi);
        add(row, parent);
        add(row, system);
        if (stacked) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = LauncherUi.dp(context, live ? 7 : 8);
            HorizontalScrollView scroll = new HorizontalScrollView(context);
            scroll.setHorizontalScrollBarEnabled(false);
            if (live) scroll.setFillViewport(true);
            scroll.addView(row);
            bar.addView(scroll, lp);
        } else {
            bar.addView(row);
        }
        return new Buttons(multi, parent, system);
    }

    private void add(LinearLayout row, TextView button) {
        if (button == null) return;
        if (live) {
            int x = LauncherUi.dp(context, 10), y = LauncherUi.dp(context, 6);
            button.setPadding(x, y, x, y);
            button.setTextSize(12f);
        }
        if (row.getChildCount() > 0) row.addView(LauncherUi.hGap(context, 6));
        row.addView(button);
    }

    void attach(LinearLayout card) {
        card.addView(bar);
        card.addView(LauncherUi.fullDivider(context, pal));
    }
}
