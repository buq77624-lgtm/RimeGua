package com.local.waylith.port;

import android.app.Dialog;
import android.content.Context;
import android.graphics.drawable.ColorDrawable;
import android.text.TextUtils;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import com.local.waylith.port.LauncherUi.Palette;

/** Window and tab controls only. The activity owns refresh, work in progress and configuration changes. */
final class AdvancedSheet {
    final Dialog dialog;
    final LinearLayout body;
    private final Context context;
    private final LinearLayout sheet, segSlot;
    private final TextView ovBadge;
    private final ScrollView sv;

    AdvancedSheet(Context context, Palette pal, boolean phone, boolean shortHeight) {
        this.context = context;
        dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setCancelable(true);

        sheet = new LinearLayout(context);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setBackground(LauncherUi.roundRect(context, pal.card | 0xff000000, pal.cardBorder, 20f));
        int hPad = LauncherUi.dp(context, phone ? 14 : 20);
        sheet.setPadding(hPad, LauncherUi.dp(context, phone ? 14 : 18), hPad, LauncherUi.dp(context, phone ? 12 : 16));

        LinearLayout head = LauncherUi.row(context);
        LinearLayout headLeft = new LinearLayout(context);
        headLeft.setOrientation(LinearLayout.VERTICAL);
        headLeft.addView(LauncherUi.text(context, "高级功能", phone ? 17f : 18.5f, pal.label, true));
        TextView subTv = LauncherUi.text(context, "热点重编译 · 多进程 · 引擎底层调优", 11.5f, pal.secondary, false);
        subTv.setPadding(0, LauncherUi.dp(context, 2), 0, 0);
        headLeft.addView(subTv);
        head.addView(headLeft, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        ovBadge = LauncherUi.tag(context, "", pal.accentTint, pal.accent);
        ovBadge.setVisibility(View.GONE);
        head.addView(ovBadge);
        head.addView(LauncherUi.hGap(context, 6));
        TextView closeX = LauncherUi.neutralButton(context, pal, "×", v -> dialog.dismiss());
        closeX.setTextSize(15f);
        closeX.setPadding(LauncherUi.dp(context, 11), LauncherUi.dp(context, 4.5f), LauncherUi.dp(context, 11), LauncherUi.dp(context, 4.5f));
        head.addView(closeX);
        sheet.addView(head);

        segSlot = new LinearLayout(context);
        segSlot.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams segLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        segLp.topMargin = LauncherUi.dp(context, 10);
        segLp.bottomMargin = LauncherUi.dp(context, 10);
        sheet.addView(segSlot, segLp);

        final int maxH = Math.round(context.getResources().getDisplayMetrics().heightPixels * (shortHeight ? 0.43f : 0.62f));
        sv = new ScrollView(context)
        {
            @Override protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec)
            {
                super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(maxH, MeasureSpec.AT_MOST));
            }
        };
        sv.setVerticalScrollBarEnabled(true);
        body = new LinearLayout(context);
        body.setOrientation(LinearLayout.VERTICAL);
        sv.addView(body, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        sheet.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout footer = LauncherUi.row(context);
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        flp.topMargin = LauncherUi.dp(context, 12);
        TextView hintTv = LauncherUi.text(context, "显示区域与底层配置在重启游戏后生效", 11f, pal.tertiary, false);
        hintTv.setSingleLine(true);
        hintTv.setEllipsize(TextUtils.TruncateAt.END);
        footer.addView(hintTv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        footer.addView(LauncherUi.hGap(context, 8));
        footer.addView(LauncherUi.primaryButton(context, pal, "完成", v -> dialog.dismiss()));
        sheet.addView(footer, flp);
    }

    void scrollToTop() {
        sv.scrollTo(0, 0);
    }

    void tabs(Palette pal, int active, LauncherUi.SegmentListener select) {
        segSlot.removeAllViews();
        segSlot.addView(LauncherUi.segmentedControl(context, pal,
                new String[]{"热点/JIT", "进程管理", "引擎调优", "缓存配置"},
                new String[]{"0", "1", "2", "3"}, String.valueOf(active), true, select));
        body.removeAllViews();
    }

    void overrides(int count) {
        if (count > 0) ovBadge.setText("已生效 " + count + " 项");
        ovBadge.setVisibility(count > 0 ? View.VISIBLE : View.GONE);
    }

    void engineSections(Palette pal, int section, LauncherUi.SegmentListener select) {
        body.addView(LauncherUi.segmentedControl(context, pal,
                new String[]{"画面", "芯片", "内存", "调度", "触控"},
                new String[]{"0", "1", "2", "3", "4"}, String.valueOf(section), true, select));
    }

    void show() {
        dialog.setContentView(sheet);
        Window w = dialog.getWindow();
        if (w != null)
        {
            w.setBackgroundDrawable(new ColorDrawable(android.graphics.Color.TRANSPARENT));
            WindowManager.LayoutParams lp = w.getAttributes();
            lp.width = LauncherUi.dialogWidthPx(context, 560);
            lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
            lp.dimAmount = 0.45f;
            w.setAttributes(lp);
            w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        }
        dialog.show();
        LauncherUi.animateSheetEnter(sheet);
    }
}
