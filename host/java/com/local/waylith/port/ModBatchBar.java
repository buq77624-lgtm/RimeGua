package com.local.waylith.port;

import android.content.Context;
import android.text.TextUtils;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import static com.local.waylith.port.LauncherUi.dp;

/** One instance per mod pane. It renders the selection but never mutates it or the draft order. */
final class ModBatchBar {
    final LinearLayout panel;
    private final boolean disabling;
    private final TextView toggle, hint, selectAll, range, apply, enableAll;
    private LauncherUi.Palette lastPalette;
    private boolean lastEnabled;
    private boolean lastRange;

    static ModBatchBar inactive(TextView toggle, LauncherUi.Palette pal,
                                View.OnClickListener onAll, View.OnClickListener onRange,
                                View.OnClickListener onEnable, View.OnClickListener onEnableAll) {
        return new ModBatchBar(toggle, pal, false, onAll, onRange, onEnable, onEnableAll);
    }

    static ModBatchBar active(TextView toggle, LauncherUi.Palette pal, View.OnClickListener onAll,
                             View.OnClickListener onRange, View.OnClickListener onDisable) {
        return new ModBatchBar(toggle, pal, true, onAll, onRange, onDisable, null);
    }

    private ModBatchBar(TextView toggle, LauncherUi.Palette pal, boolean disabling,
                        View.OnClickListener onAll, View.OnClickListener onRange,
                        View.OnClickListener onApply, View.OnClickListener onEnableAll) {
        this.toggle = toggle;
        this.disabling = disabling;
        Context c = toggle.getContext();
        panel = new LinearLayout(c);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackground(LauncherUi.roundRect(c, disabling ? pal.redTint : pal.accentTint, 0, 0f));
        panel.setPadding(dp(c, 12), dp(c, 7), dp(c, 12), dp(c, 8));
        hint = LauncherUi.text(c, "", 11.5f, disabling ? pal.red : pal.accent, true);
        hint.setSingleLine(true);
        hint.setEllipsize(TextUtils.TruncateAt.END);
        panel.addView(hint);

        LinearLayout actions = LauncherUi.row(c);
        selectAll = LauncherUi.neutralButton(c, pal, "全选", onAll);
        range = LauncherUi.neutralButton(c, pal, "连选", onRange);
        apply = disabling ? LauncherUi.destructiveButton(c, pal, "停用已选", onApply)
                          : LauncherUi.goldButton(c, pal, "启用已选", onApply);
        enableAll = disabling ? null : LauncherUi.tintedButton(c, pal, "一键全启", onEnableAll);
        addButton(actions, selectAll, 10);
        addButton(actions, range, 10);
        addButton(actions, apply, 11);
        if (enableAll != null) addButton(actions, enableAll, 10);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(c, 6);
        panel.addView(LauncherLayout.scrollWrap(c, actions), lp);
        panel.setVisibility(View.GONE);
    }

    private static void addButton(LinearLayout actions, TextView button, int horizontal) {
        Context c = actions.getContext();
        if (actions.getChildCount() > 0) actions.addView(LauncherUi.hGap(c, 6));
        int x = dp(c, horizontal);
        int y = dp(c, 5);
        button.setPadding(x, y, x, y);
        button.setTextSize(11.5f);
        actions.addView(button);
    }

    void bind(LauncherUi.Palette pal, ModSelection selection, boolean filtered, boolean moving) {
        // A swipe changes counts on every row. Only rebuild button backgrounds on a mode/theme change.
        boolean enabled = selection.enabled();
        boolean inRange = selection.rangeEnabled();
        if (lastPalette != pal || lastEnabled != enabled) {
            toggle.setText(enabled ? "完成" : "多选");
            styleToggle(toggle, pal, enabled);
        }
        if (lastPalette != pal || lastRange != inRange) {
            range.setText(inRange ? "连选 ✓" : "连选");
            styleToggle(range, pal, inRange);
        }
        lastPalette = pal;
        lastEnabled = enabled;
        lastRange = inRange;
        boolean show = enabled && !moving;
        panel.setVisibility(show ? View.VISIBLE : View.GONE);
        if (!show) return;

        int count = selection.count();
        int visible = selection.visibleCount();
        hint.setText(hintText(disabling, count, inRange, inRange && selection.anchorVisible()));
        selectAll.setText(selection.allVisibleSelected() ? "取消全选" : filtered ? "全选结果" : "全选");
        selectAll.setAlpha(visible > 0 ? 1f : 0.45f);
        String label = disabling ? "停用已选" : "启用已选";
        apply.setText(count > 0 ? label + " (" + count + ")" : label);
        apply.setAlpha(count > 0 ? 1f : 0.45f);
        if (enableAll != null) {
            enableAll.setText((filtered ? "一键启结果 (" : "一键全启 (") + visible + ")");
            enableAll.setAlpha(visible > 0 ? 1f : 0.45f);
        }
    }

    private void styleToggle(TextView button, LauncherUi.Palette pal, boolean on) {
        Context c = button.getContext();
        int ink = disabling ? (pal.dark ? pal.primaryInk : 0xFFFFFFFF) : pal.goldInk;
        button.setTextColor(on ? ink : pal.label);
        button.setBackground(on
                ? LauncherUi.tapBg(c, disabling ? pal.red : pal.accent, disabling ? pal.red : pal.accentPressed, 0, 99f)
                : LauncherUi.tapBg(c, pal.inputBg, pal.separator, 0, 99f));
    }

    static String hintText(boolean disabling, int count, boolean range, boolean anchored) {
        if (range) {
            if (!anchored) return disabling ? "区间连选已开：先点第 1 个起点，再点终点（核心本体已锁定）"
                                            : "区间连选已开：先点第 1 个起点，再点终点（类 PC Shift 连选）";
            return "区间连选已开（已选 " + count + "）：" +
                    (disabling ? "再点终点即连选中间全部（核心已锁）" : "再点终点即全选中间全部");
        }
        if (count > 0) return "已选 " + count + " 个 · 沿右侧圆圈上下滑扫连选 · 长按另一项=Shift连选";
        return disabling ? "沿右侧圆圈上下滑扫连选 · 点「连选」可跨页选（核心已锁定）"
                         : "沿右侧圆圈上下滑扫连续选 · 点「连选」可类 PC Shift 跨页选";
    }
}
