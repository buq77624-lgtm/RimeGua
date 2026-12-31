package com.local.waylith.port;

import android.app.Dialog;
import android.content.Context;
import android.graphics.drawable.ColorDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import com.local.waylith.port.LauncherTaskManager.TaskItem;
import com.local.waylith.port.LauncherUi.Palette;

/** One task center window. The activity supplies live snapshots and all service commands. */
final class TaskCenterSheet {
    final Dialog dialog;
    private final Context context;
    private final LinearLayout sheet, body;
    private final TextView meta;
    private final Consumer<TaskItem> cancel;
    private final IntConsumer switchTab;
    private Palette pal;
    private int activeTab;

    TaskCenterSheet(Context context, Palette pal, Runnable onClear,
                    Consumer<TaskItem> cancel, IntConsumer switchTab) {
        this.context = context;
        this.pal = pal;
        this.cancel = cancel;
        this.switchTab = switchTab;
        dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        sheet = new LinearLayout(context);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setBackground(LauncherUi.roundRect(context, pal.card, pal.dark ? pal.separator : pal.cardBorder, 20f));
        sheet.setPadding(LauncherUi.dp(context, 22), LauncherUi.dp(context, 20), LauncherUi.dp(context, 22), LauncherUi.dp(context, 18));

        LinearLayout top = LauncherUi.row(context);
        top.addView(LauncherUi.text(context, "后台任务与进度中心", 17f, pal.label, true),
            new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        meta = LauncherUi.goldTag(context, pal, "");
        top.addView(meta);
        sheet.addView(top);

        final int maxH = (int) (context.getResources().getDisplayMetrics().heightPixels * 0.58f);
        ScrollView sv = new ScrollView(context)
        {
            @Override protected void onMeasure(int wSpec, int hSpec)
            {
                super.onMeasure(wSpec, MeasureSpec.makeMeasureSpec(maxH, MeasureSpec.AT_MOST));
            }
        };
        sv.setBackground(LauncherUi.roundRect(context, pal.dark ? 0xFF100F0D : 0xFFF3F0EA, pal.separator, 12f));
        sv.setPadding(LauncherUi.dp(context, 12), LauncherUi.dp(context, 12), LauncherUi.dp(context, 12), LauncherUi.dp(context, 12));

        body = new LinearLayout(context);
        body.setOrientation(LinearLayout.VERTICAL);
        sv.addView(body, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = LauncherUi.dp(context, 12);
        sheet.addView(sv, slp);

        LinearLayout footer = LauncherUi.row(context);
        footer.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        footer.addView(LauncherUi.neutralButton(context, pal, "清空已结束", v -> onClear.run()));
        footer.addView(LauncherUi.flexSpacer(context));
        footer.addView(LauncherUi.primaryButton(context, pal, "关闭", v -> dialog.dismiss()));
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        flp.topMargin = LauncherUi.dp(context, 16);
        sheet.addView(footer, flp);

        dialog.setContentView(sheet);
        Window w = dialog.getWindow();
        if (w != null)
        {
            w.setBackgroundDrawable(new ColorDrawable(android.graphics.Color.TRANSPARENT));
            WindowManager.LayoutParams lp = w.getAttributes();
            int screenW = context.getResources().getDisplayMetrics().widthPixels;
            lp.width = Math.min(LauncherUi.dp(context, 560), (int) (screenW * 0.90f));
            lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
            lp.dimAmount = 0.44f;
            w.setAttributes(lp);
            w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        }
    }

    void show() {
        dialog.show();
        LauncherUi.animateSheetEnter(sheet);
    }

    void begin(Palette palette, int tab, int running, int records) {
        pal = palette;
        activeTab = tab;
        body.removeAllViews();
        meta.setText(running > 0 ? ("进行中 " + running + " 项") : ("共 " + records + " 条记录"));
    }

    void showEmpty() {
        TextView empty = LauncherUi.text(context, "暂无后台任务。\n诸如扫描缺失汉化、预检、超大贴图扫描、离线预编译等都会在此显示进度，并可自由切换页面。", 13f, pal.secondary, false);
        empty.setLineSpacing(LauncherUi.dp(context, 3.5f), 1f);
        empty.setPadding(LauncherUi.dp(context, 6), LauncherUi.dp(context, 10), LauncherUi.dp(context, 6), LauncherUi.dp(context, 10));
        body.addView(empty);
    }

    private LinearLayout actions() {
        LinearLayout row = LauncherUi.row(context);
        row.setGravity(Gravity.END);
        return row;
    }

    private void separate(LinearLayout row) {
        if (row.getChildCount() != 0) row.addView(LauncherUi.hGap(context, 8));
    }

    private void beforeCard() {
        if (body.getChildCount() != 0) body.addView(LauncherUi.vGap(context, 8));
    }

    private void finishCard(LinearLayout card, LinearLayout actions, int targetTab, String label) {
        if (targetTab >= 0 && activeTab != targetTab) {
            separate(actions);
            actions.addView(LauncherUi.tintedButton(context, pal, label, v -> {
                dialog.dismiss();
                switchTab.accept(targetTab);
            }));
        }
        TaskCards.attachActions(context, card, actions);
        body.addView(card);
    }

    void service(String title, int pct, String status, int targetTab, Runnable stop) {
        beforeCard();
        LinearLayout card = TaskCards.service(context, pal, title, pct, status);
        LinearLayout actions = actions();
        if (stop != null) actions.addView(LauncherUi.destructiveButton(context, pal, "停止", v -> stop.run()));
        finishCard(card, actions, targetTab, "前往查看");
    }

    void managed(TaskItem item) {
        beforeCard();
        LinearLayout card = TaskCards.managed(context, pal, item);
        LinearLayout actions = actions();
        if (item.isRunning() && item.cancellable) {
            actions.addView(LauncherUi.destructiveButton(context, pal, item.isCancelled() ? "正在停止…" : "停止",
                    v -> cancel.accept(item)));
        }
        if (!item.getDetailsSnapshot().isEmpty()) {
            separate(actions);
            actions.addView(LauncherUi.neutralButton(context, pal, "查看明细", v ->
                    LauncherUi.showAppleScrollDialog(context, item.title + " — 详细报告",
                            item.getDetailsSnapshot(), null, null, "关闭")));
        }
        if (!item.isRunning() && item.actionLabel != null && !item.actionLabel.isEmpty() && item.actionRunnable != null) {
            separate(actions);
            actions.addView(LauncherUi.primaryButton(context, pal, item.actionLabel, v -> {
                dialog.dismiss();
                item.actionRunnable.run();
            }));
        }
        finishCard(card, actions, item.targetTab, "前往页面");
    }
}
