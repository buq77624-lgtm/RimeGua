package com.local.waylith.port;

import android.widget.TextView;

import java.util.List;
import java.util.Locale;

import com.local.waylith.port.LauncherBackend.LoadOrderDiag;
import com.local.waylith.port.LauncherBackend.ModIssue;

/** Presentation only. Diagnostics are computed by the order engine, never while formatting. */
final class ModDiagnostics {
    private ModDiagnostics() {}

    static String counts(int enabled, int installed, boolean phone) {
        String text = "已启用 " + enabled + (phone ? "" : " 个");
        return installed < 0 ? text : text + (phone ? " / " : " · 本地总计 ") + installed;
    }

    static String label(LoadOrderDiag diag, boolean phone, boolean indexing) {
        if (diag == null) return indexing ? "正在索引依赖规则…" : "点击扫描依赖";
        if (diag.errorCount > 0) {
            String warnings = diag.warnCount == 0 ? ""
                : " · " + diag.warnCount + (phone ? " 警" : " 强提醒");
            return diag.errorCount + (phone ? " 错" : " 错误") + warnings + " ›";
        }
        if (diag.warnCount > 0) return diag.warnCount + (phone ? " 条提醒 ›" : " 条强排序提醒 ›");
        String ok = phone ? "健康" : "排序健康";
        return diag.infoCount == 0 ? ok + " ✓" : ok + " · " + diag.infoCount + (phone ? " ›" : " 参考 ›");
    }

    static void bindBadge(TextView badge, LauncherUi.Palette pal, LoadOrderDiag diag,
                          boolean phone, boolean indexing) {
        int bg, fg;
        if (diag == null) {
            bg = pal.accentTint;
            fg = pal.accent;
        } else if (diag.errorCount > 0) {
            bg = pal.redTint;
            fg = pal.red;
        } else if (diag.warnCount > 0) {
            bg = pal.orangeTint;
            fg = pal.orange;
        } else {
            bg = pal.greenTint;
            fg = pal.green;
        }
        badge.setText(label(diag, phone, indexing));
        badge.setBackground(LauncherUi.roundRect(badge.getContext(), bg, 0, 12f));
        badge.setTextColor(fg);
    }

    static String details(LoadOrderDiag diag, List<String> notes) {
        StringBuilder sb = new StringBuilder();
        if (diag != null)
        {
            sb.append("错误 ").append(diag.errorCount)
              .append(" 条 · 强约束提醒 ").append(diag.warnCount)
              .append(" 条 · 弱建议/兼容参考 ").append(diag.infoCount).append(" 条");
            if (diag.suggestedMoveCount > 0)
            {
                sb.append(" · RimArcho 预计调整 ").append(diag.suggestedMoveCount).append(" 项");
            }
            sb.append('\n');
            appendIssuesSection(sb, diag.allIssues, 2, "【错误（必须处理）】", 40);
            appendIssuesSection(sb, diag.allIssues, 1, "【强约束提醒（影响加载与依赖）】", 40);
            appendIssuesSection(sb, diag.allIssues, 0, "【弱建议 / 兼容参考（通常无害）】", 30);
        }
        if (notes != null && !notes.isEmpty())
        {
            sb.append("\n【最近一次 RimArcho 排序说明】\n");
            int cap = Math.min(20, notes.size());
            for (int i = 0; i < cap; i++) sb.append("• ").append(notes.get(i)).append('\n');
        }
        return sb.toString().trim();
    }

    private static void appendIssuesSection(StringBuilder sb, List<ModIssue> all, int targetSev, String header, int limit)
    {
        int shown = 0, total = 0;
        for (ModIssue iss : all)
        {
            if (iss.severity == targetSev)
            {
                total++;
                if (shown == 0) sb.append('\n').append(header).append('\n');
                if (shown < limit)
                {
                    String posPrefix = iss.currentPos > 0 ? String.format(Locale.US, "#%03d ", iss.currentPos) : "";
                    sb.append("• ").append(posPrefix).append(iss.modName).append(" — ").append(iss.message).append('\n');
                    shown++;
                }
            }
        }
        if (total > shown) sb.append("…另有 ").append(total - shown).append(" 条\n");
    }
}
