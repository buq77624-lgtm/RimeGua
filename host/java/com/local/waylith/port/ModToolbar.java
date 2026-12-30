package com.local.waylith.port;

import android.content.Context;
import android.text.TextUtils;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.function.Consumer;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;
import static com.local.waylith.port.LauncherUi.dp;
import static com.local.waylith.port.LauncherUi.hGap;

/** The action bars render commands only. The activity owns the current draft and all mutations. */
final class ModToolbar {
    enum Action {
        ISSUES, SORT, SNAPSHOTS, SAVE, EXPORT, TOOLS,
        TOP, AFTER_DLC, EXACT, BOTTOM, CANCEL
    }

    final LinearLayout card;
    final TextView missing;
    private final TextView count, dirty, diagnostics;
    private final Consumer<Action> dispatch;

    ModToolbar(Context c, LauncherUi.Palette pal, boolean portrait, boolean compact, boolean shortHeight,
               Consumer<Action> dispatch) {
        this.dispatch = dispatch;
        card = LauncherUi.glassCard(c, pal, compact ? 12f : 16f, shortHeight ? 5f : portrait ? 8f : 10f);
        LinearLayout strip = LauncherUi.row(c);
        if (compact) strip.setOrientation(LinearLayout.VERTICAL);

        LinearLayout meta = LauncherUi.row(c);
        count = LauncherUi.text(c, "", compact ? 13f : 14.5f, pal.label, true);
        count.setSingleLine(true);
        count.setEllipsize(TextUtils.TruncateAt.END);
        meta.addView(count, portrait ? weighted() : new LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT));
        meta.addView(hGap(c, 6));
        dirty = LauncherUi.tag(c, portrait ? "未保存" : "未保存更改", pal.orangeTint, pal.orange);
        dirty.setVisibility(View.GONE);
        LinearLayout.LayoutParams dirtyLp = new LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT);
        dirtyLp.rightMargin = dp(c, 6);
        meta.addView(dirty, dirtyLp);
        diagnostics = LauncherUi.tag(c, "检测中…", pal.accentTint, pal.accent);
        diagnostics.setSingleLine(true);
        diagnostics.setOnClickListener(click(Action.ISSUES));
        LauncherUi.attachPressMotion(diagnostics);
        meta.addView(diagnostics);
        missing = LauncherUi.tag(c, "", pal.accentTint, pal.accent);
        missing.setSingleLine(true);
        LauncherUi.attachPressMotion(missing);
        meta.addView(missing);

        if (portrait || compact) {
            strip.addView(portrait ? meta : LauncherLayout.scrollWrap(c, meta), fullWidth());
        } else {
            strip.addView(meta, weighted());
        }

        LinearLayout buttons = LauncherUi.row(c);
        TextView sort = LauncherUi.tintedButton(c, pal, "智能排序", click(Action.SORT));
        TextView snapshot = LauncherUi.neutralButton(c, pal, portrait ? "快照" : "快照回滚", click(Action.SNAPSHOTS));
        TextView save = LauncherUi.goldButton(c, pal, "保存应用", click(Action.SAVE));
        TextView tools = LauncherUi.neutralButton(c, pal, portrait ? "工具 ▾" : "方案与工具 ▾", click(Action.TOOLS));
        if (portrait) {
            for (TextView button : new TextView[] { sort, snapshot, save, tools }) {
                button.setTextSize(12f);
                button.setSingleLine(true);
                pad(button, 4, 8);
                LinearLayout.LayoutParams lp = weighted();
                if (button != tools) lp.rightMargin = dp(c, 6);
                buttons.addView(button, lp);
            }
        } else {
            TextView export = LauncherUi.neutralButton(c, pal, "导出 .rml", click(Action.EXPORT));
            for (TextView button : new TextView[] { sort, snapshot, save, export, tools }) {
                if (buttons.getChildCount() > 0) buttons.addView(hGap(c, 7));
                buttons.addView(button);
            }
        }
        View actions = portrait ? buttons : LauncherLayout.scrollWrap(c, buttons);
        if (compact || portrait) {
            LinearLayout.LayoutParams lp = fullWidth();
            lp.topMargin = dp(c, 8);
            strip.addView(actions, lp);
        } else {
            strip.addView(actions);
        }
        card.addView(strip);
        LinearLayout.LayoutParams lp = fullWidth();
        lp.bottomMargin = dp(c, compact || shortHeight ? 6 : 10);
        card.setLayoutParams(lp);
    }

    void bind(LauncherUi.Palette pal, boolean changed, int enabled, int installed,
              LauncherBackend.LoadOrderDiag diag, boolean phone, boolean indexing) {
        dirty.setVisibility(changed ? View.VISIBLE : View.GONE);
        count.setText(ModDiagnostics.counts(enabled, installed, phone));
        ModDiagnostics.bindBadge(diagnostics, pal, diag, phone, indexing);
    }

    private View.OnClickListener click(Action action) {
        return v -> dispatch.accept(action);
    }

    final class MoveBar {
        private final LinearLayout banner;
        private final TextView title;

        MoveBar(LinearLayout parent, LauncherUi.Palette pal) {
            Context c = parent.getContext();
            banner = new LinearLayout(c);
            banner.setOrientation(LinearLayout.VERTICAL);
            banner.setBackground(LauncherUi.roundRect(c, pal.accentTint, pal.accent, 0f));
            banner.setPadding(dp(c, 14), dp(c, 8), dp(c, 12), dp(c, 8));
            LinearLayout top = LauncherUi.row(c);
            title = LauncherUi.text(c, "", 13f, pal.accent, true);
            title.setSingleLine(true);
            title.setEllipsize(TextUtils.TruncateAt.END);
            top.addView(title, weighted());
            top.addView(hGap(c, 6));
            LinearLayout buttons = LauncherUi.row(c);
            add(buttons, LauncherUi.tintedButton(c, pal, "置顶", click(Action.TOP)));
            add(buttons, LauncherUi.tintedButton(c, pal, "DLC后", click(Action.AFTER_DLC)));
            add(buttons, LauncherUi.neutralButton(c, pal, "指定#", click(Action.EXACT)));
            add(buttons, LauncherUi.neutralButton(c, pal, "置底", click(Action.BOTTOM)));
            add(buttons, LauncherUi.destructiveButton(c, pal, "取消", click(Action.CANCEL)));
            top.addView(LauncherLayout.scrollWrap(c, buttons));
            banner.addView(top);
            TextView tip = LauncherUi.text(c, "滚动或搜索目标模组，点击其右侧「放上面 / 放下面」直接插入该模组前后",
                11f, pal.secondary, false);
            tip.setPadding(0, dp(c, 3), 0, 0);
            banner.addView(tip);
            banner.setVisibility(View.GONE);
            parent.addView(banner);
        }

        private void add(LinearLayout buttons, TextView button) {
            if (buttons.getChildCount() > 0) buttons.addView(hGap(button.getContext(), 5));
            pad(button, 9, 4.5f);
            button.setTextSize(11.5f);
            buttons.addView(button);
        }

        void bind(int slot, String name) {
            if (slot >= 0) title.setText("正在移动：#" + (slot + 1) + " · " + name);
            banner.setVisibility(slot >= 0 ? View.VISIBLE : View.GONE);
        }
    }

    private static LinearLayout.LayoutParams fullWidth() {
        return new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
    }

    private static LinearLayout.LayoutParams weighted() {
        return new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f);
    }

    private static void pad(View view, int x, float y) {
        int h = dp(view.getContext(), x);
        int v = dp(view.getContext(), y);
        view.setPadding(h, v, h, v);
    }
}
