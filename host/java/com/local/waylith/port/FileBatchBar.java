package com.local.waylith.port;

import android.content.Context;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.function.Consumer;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;
import static com.local.waylith.port.LauncherUi.dp;

/** Action bars for virtualized and inline file lists. Does not retain files or perform operations. */
final class FileBatchBar {
    enum Action { ALL, RANGE, INVERT, CLEAR, EXPORT, BACKUP, DELETE }
    final LinearLayout root;
    private final TextView summary, all, range;
    private final Operations operations;

    FileBatchBar(Context c, LauncherUi.Palette pal, boolean compact, Consumer<Action> dispatch) {
        root = new LinearLayout(c);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(LauncherUi.roundRect(c, pal.accentTint, 0, 0f));
        root.setPadding(dp(c, 12), dp(c, 7), dp(c, 12), dp(c, 8));
        summary = LauncherUi.text(c, message(false, false, false, 0), 11.5f, pal.accent, true);
        summary.setSingleLine(true);
        summary.setEllipsize(TextUtils.TruncateAt.END);
        root.addView(summary);

        LinearLayout selection = LauncherUi.row(c);
        all = LauncherUi.neutralButton(c, pal, "全选", v -> dispatch.accept(Action.ALL));
        range = LauncherUi.neutralButton(c, pal, "连选", v -> dispatch.accept(Action.RANGE));
        TextView invert = LauncherUi.neutralButton(c, pal, "反选", v -> dispatch.accept(Action.INVERT));
        TextView clear = LauncherUi.neutralButton(c, pal, "清空", v -> dispatch.accept(Action.CLEAR));
        for (TextView button : new TextView[]{all, range, invert, clear}) {
            if (button != all) selection.addView(LauncherUi.hGap(c, 6));
            button.setPadding(dp(c, 10), dp(c, 5), dp(c, 10), dp(c, 5));
            button.setTextSize(11.5f);
            selection.addView(button);
        }
        addRow(LauncherLayout.scrollWrap(c, selection), dp(c, 6));

        operations = new Operations(c, pal, compact, false, dispatch);
        addRow(operations.row, dp(c, 7));
        root.setVisibility(View.GONE);
    }

    private void addRow(View row, int margin) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
        lp.topMargin = margin;
        root.addView(row, lp);
    }

    /** Inline lists only count selectable entries that survived the current filter. */
    static final class Inline {
        final LinearLayout root;
        private final TextView summary;
        private final Operations operations;

        Inline(Context c, LauncherUi.Palette pal, boolean compact, boolean busy, int count, int total,
               Consumer<Action> dispatch) {
            root = new LinearLayout(c);
            root.setOrientation(LinearLayout.VERTICAL);
            int outer = dp(c, compact ? 12 : 16);
            root.setPadding(outer, dp(c, 8), outer, dp(c, 8));
            LinearLayout panel = new LinearLayout(c);
            panel.setOrientation(LinearLayout.VERTICAL);
            panel.setBackground(LauncherUi.roundRect(c, pal.accentTint, pal.separator, 12f));
            int inner = dp(c, compact ? 10 : 12);
            panel.setPadding(inner, dp(c, 9), inner, dp(c, 9));

            LinearLayout selection = LauncherUi.row(c);
            selection.setGravity(Gravity.CENTER_VERTICAL);
            summary = LauncherUi.text(c, inlineMessage(busy, count, total), 11.5f, pal.label, true);
            summary.setSingleLine(true);
            summary.setEllipsize(TextUtils.TruncateAt.END);
            selection.addView(summary, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f));
            selection.addView(LauncherUi.hGap(c, 6));
            selection.addView(LauncherUi.neutralButton(c, pal, "全选", v -> dispatch.accept(Action.ALL)));
            selection.addView(LauncherUi.hGap(c, 6));
            selection.addView(LauncherUi.neutralButton(c, pal, "反选", v -> dispatch.accept(Action.INVERT)));
            selection.addView(LauncherUi.hGap(c, 6));
            selection.addView(LauncherUi.neutralButton(c, pal, "清空", v -> dispatch.accept(Action.CLEAR)));
            panel.addView(selection);
            panel.addView(LauncherUi.vGap(c, 8));
            operations = new Operations(c, pal, compact, true, dispatch);
            if (count == 0 || busy) operations.setAlpha(0.55f);
            panel.addView(operations.row);
            root.addView(panel);
        }

        void bind(boolean busy, int count, int total) {
            summary.setText(inlineMessage(busy, count, total));
            operations.setAlpha(count == 0 || busy ? 0.55f : 1f);
        }
    }

    static String inlineMessage(boolean busy, int count, int total) {
        return busy ? "正在执行批量操作…" : "已选 " + count + " / " + total + " 项 · 沿右侧勾选框拖动连选";
    }

    private static final class Operations {
        final LinearLayout row;
        final TextView export, backup, delete;

        Operations(Context c, LauncherUi.Palette pal, boolean compact, boolean inline, Consumer<Action> dispatch) {
            row = LauncherUi.row(c);
            export = LauncherUi.tintedButton(c, pal, "导出ZIP", v -> dispatch.accept(Action.EXPORT));
            backup = LauncherUi.neutralButton(c, pal, "备份", v -> dispatch.accept(Action.BACKUP));
            delete = LauncherUi.neutralButton(c, pal, "删除", v -> dispatch.accept(Action.DELETE));
            delete.setTextColor(pal.red);
            if (!compact) row.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
            for (TextView button : new TextView[]{export, backup, delete}) {
                if (!inline) button.setTextSize(12f);
                if (compact) {
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f);
                    if (button != delete) lp.rightMargin = dp(c, 6);
                    row.addView(button, lp);
                } else {
                    if (button != export) row.addView(LauncherUi.hGap(c, 8));
                    row.addView(button);
                }
            }
        }

        void setAlpha(float alpha) {
            export.setAlpha(alpha);
            backup.setAlpha(alpha);
            delete.setAlpha(alpha);
        }
    }

    static String message(boolean busy, boolean selectingRange, boolean hasAnchor, int count) {
        if (busy) return "正在后台处理批量任务…";
        if (selectingRange) return hasAnchor
                ? "区间连选已开（已选 " + count + "）：再点终点即全选中间全部"
                : "区间连选已开：先点起点，再点终点（类 PC Shift 连选）";
        return count > 0 ? "已选 " + count + " 项 · 沿右侧圆圈上下滑扫连选 · 长按另一项=Shift连选"
                         : "沿右侧圆圈上下滑扫连续选 · 点「连选」可类 PC Shift 跨页选";
    }

    void bind(Context c, LauncherUi.Palette pal, boolean busy, boolean selectingRange, boolean hasAnchor,
              int count, FileSelection.Visible visible, boolean filtered, boolean inExports, boolean inBackups) {
        summary.setText(message(busy, selectingRange, hasAnchor, count));
        all.setText(visible == FileSelection.Visible.ALL ? "取消全选" : (filtered ? "全选结果" : "全选"));
        all.setAlpha(visible == FileSelection.Visible.NONE_SELECTABLE ? 0.45f : 1f);
        range.setText(selectingRange ? "连选 ✓" : "连选");
        range.setTextColor(selectingRange ? pal.goldInk : pal.label);
        range.setBackground(selectingRange
                ? LauncherUi.tapBg(c, pal.accent, pal.accentPressed, 0, 99f)
                : LauncherUi.tapBg(c, pal.inputBg, pal.separator, 0, 99f));
        String suffix = count > 0 ? " (" + count + ")" : "";
        operations.export.setVisibility(inExports ? View.GONE : View.VISIBLE);
        operations.export.setText((inBackups ? "导出下载" : "导出ZIP") + suffix);
        operations.backup.setVisibility(inBackups ? View.GONE : View.VISIBLE);
        operations.backup.setText((inExports ? "转存备份" : "备份") + suffix);
        operations.delete.setText("删除" + suffix);
        operations.setAlpha(count > 0 && !busy ? 1f : 0.48f);
    }
}
