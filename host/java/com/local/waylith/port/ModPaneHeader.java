package com.local.waylith.port;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;
import static com.local.waylith.port.LauncherUi.dp;

/** Header and container of one mod pane. Keep the buttons in their original per-pane order. */
final class ModPaneHeader {
    final LinearLayout panel;
    final TextView multi;
    private final TextView title, action;
    private final boolean active;

    ModPaneHeader(Context c, LauncherUi.Palette pal, boolean active, boolean phone, boolean shortHeight,
                  View.OnClickListener onMulti, View.OnClickListener onAction) {
        this.active = active;
        panel = LauncherUi.groupCard(c, pal);
        panel.setClipToOutline(true);
        LinearLayout header = LauncherUi.row(c);
        header.setPadding(dp(c, phone ? 12 : 16), dp(c, shortHeight ? 6 : 9),
            dp(c, phone ? 12 : 14), dp(c, shortHeight ? 5 : 7));
        LinearLayout labels = new LinearLayout(c);
        labels.setOrientation(LinearLayout.VERTICAL);
        if (!shortHeight) {
            if (active) {
                LinearLayout kick = LauncherUi.row(c);
                kick.addView(LauncherUi.kicker(c, pal, "ACTIVE LOAD ORDER"));
                kick.addView(LauncherUi.hGap(c, 8));
                kick.addView(LauncherUi.text(c, "按住 ≡ 拖动 · 点序号拎起放置", 11f, pal.tertiary, false));
                labels.addView(kick);
            } else {
                labels.addView(LauncherUi.kicker(c, pal, "INACTIVE POOL"));
            }
        }
        title = LauncherUi.text(c, active ? "已启用排序" : "未启用模组", phone ? 14.5f : 16f, pal.label, true);
        if (!shortHeight) title.setPadding(0, dp(c, 2), 0, 0);
        labels.addView(title);
        header.addView(labels, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f));

        multi = button(c, pal, "多选", onMulti);
        action = button(c, pal, active ? "放弃更改" : "刷新", onAction);
        if (active) action.setVisibility(View.GONE);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT);
        lp.rightMargin = dp(c, 6);
        header.addView(active ? action : multi, lp);
        header.addView(active ? multi : action);
        panel.addView(header);
        panel.addView(LauncherUi.fullDivider(c, pal));
    }

    private static TextView button(Context c, LauncherUi.Palette pal, String label, View.OnClickListener onClick) {
        TextView button = LauncherUi.neutralButton(c, pal, label, onClick);
        int h = dp(c, 10), v = dp(c, 6);
        button.setPadding(h, v, h, v);
        button.setTextSize(12f);
        return button;
    }

    void bind(int count, boolean dirty, boolean indexing) {
        title.setText(titleText(active, count));
        if (active) action.setVisibility(dirty ? View.VISIBLE : View.GONE);
        else action.setText(indexing ? "索引中…" : "刷新");
    }

    static String titleText(boolean active, int count) {
        if (active) return "已启用排序（#" + count + "）";
        return count < 0 ? "未启用模组" : "未启用模组（" + count + "）";
    }

    static TextView switchButton(Context c, String text, int color, View.OnClickListener action) {
        TextView tab = LauncherUi.text(c, text, 12.5f, color, true);
        tab.setGravity(Gravity.CENTER);
        int h = dp(c, 10), v = dp(c, 8);
        tab.setPadding(h, v, h, v);
        tab.setOnClickListener(action);
        return tab;
    }
}
