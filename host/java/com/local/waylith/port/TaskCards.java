package com.local.waylith.port;

import android.content.Context;
import android.text.TextUtils;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

/** Task center display only. Buttons, cancellation and navigation are owned by the activity. */
final class TaskCards {
    private TaskCards() {}

    private static LinearLayout base(Context context, LauncherUi.Palette pal) {
        LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(LauncherUi.roundRect(context, pal.card, pal.cardBorder, 12f));
        card.setPadding(LauncherUi.dp(context, 14), LauncherUi.dp(context, 11), LauncherUi.dp(context, 14), LauncherUi.dp(context, 11));
        return card;
    }

    static LinearLayout service(Context context, LauncherUi.Palette pal, String title, int pct, String statusLine) {
        LinearLayout card = base(context, pal);
        LinearLayout head = LauncherUi.row(context);
        head.addView(LauncherUi.text(context, title, 14f, pal.label, true),
            new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(LauncherUi.tag(context, pct >= 0 ? (pct + "%") : "运行中", pal.greenTint, pal.green));
        card.addView(head);

        if (pct >= 0)
        {
            ProgressBar pb = LauncherUi.appleProgressBar(context, pal);
            pb.setProgress(Math.max(0, Math.min(100, pct)));
            card.addView(pb);
        }
        else
        {
            card.addView(LauncherUi.vGap(context, 6));
        }

        TextView sub = LauncherUi.text(context, statusLine, 12f, pal.secondary, false);
        sub.setMaxLines(2);
        sub.setEllipsize(TextUtils.TruncateAt.END);
        card.addView(sub);
        return card;
    }

    static LinearLayout managed(Context context, LauncherUi.Palette pal, LauncherTaskManager.TaskItem it) {
        LinearLayout card = base(context, pal);
        LinearLayout head = LauncherUi.row(context);
        head.addView(LauncherUi.text(context, it.title, 14f, pal.label, true),
            new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        String stateTxt;
        int tBg, tFg;
        if (it.isRunning())
        {
            stateTxt = it.progress >= 0 ? (it.progress + "%") : "进行中";
            tBg = pal.accentTint;
            tFg = pal.accent;
        }
        else if (it.state == LauncherTaskManager.STATE_ERROR)
        {
            stateTxt = "失败";
            tBg = pal.redTint;
            tFg = pal.red;
        }
        else if (it.state == LauncherTaskManager.STATE_CANCELLED)
        {
            stateTxt = "已停止";
            tBg = pal.orangeTint;
            tFg = pal.orange;
        }
        else
        {
            stateTxt = "已完成";
            tBg = pal.greenTint;
            tFg = pal.green;
        }
        head.addView(LauncherUi.tag(context, stateTxt, tBg, tFg));
        card.addView(head);

        if (it.isRunning())
        {
            if (it.progress >= 0)
            {
                ProgressBar pb = LauncherUi.appleProgressBar(context, pal);
                pb.setProgress(Math.max(0, Math.min(100, it.progress)));
                card.addView(pb);
            }
            else
            {
                LinearLayout spinRow = LauncherUi.row(context);
                spinRow.setPadding(0, LauncherUi.dp(context, 6), 0, LauncherUi.dp(context, 2));
                ProgressBar spin = new ProgressBar(context);
                spinRow.addView(spin, new LinearLayout.LayoutParams(LauncherUi.dp(context, 16), LauncherUi.dp(context, 16)));
                spinRow.addView(LauncherUi.hGap(context, 8));
                long sec = Math.max(0L, (System.currentTimeMillis() - it.startedAt) / 1000L);
                spinRow.addView(LauncherUi.text(context, "后台运行中（已耗时 " + sec + "s），可自由切换页面", 11.5f, pal.tertiary, false));
                card.addView(spinRow);
            }
        }
        else
        {
            card.addView(LauncherUi.vGap(context, 4));
        }

        String line = it.isRunning() ? it.status : it.resultSummary;
        if (line != null && !line.isEmpty())
        {
            TextView sub = LauncherUi.text(context, line, 12.5f, it.state == LauncherTaskManager.STATE_ERROR ? pal.red : pal.secondary, false);
            sub.setMaxLines(3);
            sub.setEllipsize(TextUtils.TruncateAt.END);
            sub.setLineSpacing(LauncherUi.dp(context, 2), 1f);
            card.addView(sub);
        }
        return card;
    }

    static void attachActions(Context context, LinearLayout card, LinearLayout actions) {
        if (actions.getChildCount() == 0) return;
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = LauncherUi.dp(context, 8);
        card.addView(actions, lp);
    }
}
