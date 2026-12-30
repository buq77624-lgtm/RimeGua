package com.local.waylith.port;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.function.IntConsumer;

import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;
import static com.local.waylith.port.LauncherUi.dp;

/** Builds the six tab buttons only. The host retains the indicator, layout listener and tab state. */
final class DockTabs {
    private final boolean portrait;
    private final String[] labels;
    private final int horizontal, vertical, inset, gap;
    private final float padding, size;

    DockTabs(boolean phonePort, boolean phoneLand, boolean narrow, boolean compact, boolean shortHeight) {
        portrait = phonePort;
        horizontal = portrait ? 4 : phoneLand ? 6 : narrow ? 5 : 8;
        vertical = phoneLand ? 3 : shortHeight || portrait ? 4 : 6;
        inset = portrait ? 3 : phoneLand ? 12 : narrow ? 10 : compact ? 12 : 15;
        padding = phoneLand ? 5.5f : shortHeight ? 7 : portrait || narrow ? 8.5f : 10;
        size = portrait || phoneLand ? 12f : narrow ? 12.5f : 13.5f;
        gap = narrow ? 2 : 4;
        if (portrait || phoneLand || narrow) {
            String home = "首页";
            labels = new String[]{home, "存档", "模组", "工坊", "翻译", "文件"};
        } else {
            labels = new String[]{"首页", "版本与存档", "模组管理", "工坊下载", "翻译排错", "文件管理"};
        }
    }

    void pad(Context c, LinearLayout dock) {
        int x = dp(c, horizontal);
        int y = dp(c, vertical);
        dock.setPadding(x, y, x, y);
    }

    void populate(Context c, LauncherUi.Palette pal, LinearLayout dock, int active, int aiIndex,
                  LinearLayout[] items, TextView[] titles, TextView[] badges, IntConsumer select) {
        int x = dp(c, inset);
        int y = dp(c, padding);
        for (int i = 0; i < labels.length; i++) {
            final int index = i;
            LinearLayout pill = LauncherUi.row(c);
            pill.setPadding(x, y, x, y);
            if (portrait) {
                pill.setGravity(Gravity.CENTER);
                pill.setMinimumHeight(dp(c, 38));
            }
            pill.setClickable(true);
            pill.setFocusable(true);
            pill.setOnClickListener(v -> select.accept(index));
            LauncherUi.attachPressMotion(pill);

            TextView label = LauncherUi.text(c, labels[i], size, pal.label, true);
            label.setSingleLine(true);
            if (portrait) {
                label.setGravity(Gravity.CENTER);
                label.setTextSize(11.5f);
                label.setCompoundDrawables(null, new PanelIcon(i, i == active ? pal.primaryInk : pal.secondary, dp(c, 18)), null, null);
                label.setCompoundDrawablePadding(dp(c, 2));
                pill.setPadding(0, dp(c, 5), 0, dp(c, 5));
            } else if (i == aiIndex) {
                boolean selected = i == active;
                LauncherUi.attachLeadingSparkle(c, label, 12f, !selected && pal.gemini, false,
                        selected ? pal.primaryInk : pal.accent);
            }
            pill.addView(label);
            TextView badge = LauncherUi.text(c, "", 10.5f, pal.tertiary, true);
            badge.setPadding(dp(c, 5), 0, 0, 0);
            badge.setVisibility(View.GONE);
            pill.addView(badge);
            items[i] = pill;
            titles[i] = label;
            badges[i] = badge;

            LinearLayout.LayoutParams lp = portrait
                    ? new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)
                    : new LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT);
            if (!portrait && i < labels.length - 1) lp.rightMargin = dp(c, gap);
            dock.addView(pill, lp);
        }
    }
}
