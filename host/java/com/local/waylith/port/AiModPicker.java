package com.local.waylith.port;

import android.app.Dialog;
import android.content.Context;
import android.graphics.drawable.ColorDrawable;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Translation scope picker. Read the latest index on each search while the dialog is open. */
final class AiModPicker {
    interface Editor {
        List<LauncherBackend.ModMeta> mods();
        String selection();
        void select(String modId, Dialog dialog);
    }

    private final Context context;
    private final LauncherUi.Palette pal;
    private final Editor editor;

    AiModPicker(Context context, LauncherUi.Palette pal, Editor editor) {
        this.context = context;
        this.pal = pal;
        this.editor = editor;
    }

    void show(boolean phone, boolean portrait, Map<String, Integer> counts)
    {
        final Dialog dlg = new Dialog(context);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dlg.setCancelable(true);

        LinearLayout sheet = new LinearLayout(context);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setBackground(LauncherUi.roundRect(context, pal.card, pal.cardBorder, 20f));
        int hPad = LauncherUi.dp(context, phone ? 14 : 20);
        sheet.setPadding(hPad, LauncherUi.dp(context, 16), hPad, LauncherUi.dp(context, 14));

        sheet.addView(LauncherUi.text(context, "选择要查看的模组", 17f, pal.label, true));
        TextView sub = LauncherUi.text(context,
            "输入关键词即时筛选（模组名或 packageId）；右侧数字是该模组的 AI 译文文件数", 11.5f, pal.secondary, false);
        sub.setPadding(0, LauncherUi.dp(context, 2), 0, LauncherUi.dp(context, 8));
        sheet.addView(sub);

        final EditText filter = LauncherUi.input(context, pal, "搜索模组，例：Vanilla / 中文名 / 作者包名", "", false);
        sheet.addView(filter, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        final int maxH = Math.round(context.getResources().getDisplayMetrics().heightPixels * 0.52f);
        final ScrollView sv = new ScrollView(context)
        {
            @Override protected void onMeasure(int wSpec, int hSpec)
            {
                super.onMeasure(wSpec, MeasureSpec.makeMeasureSpec(maxH, MeasureSpec.AT_MOST));
            }
        };
        sv.setVerticalScrollBarEnabled(true);
        final LinearLayout listBox = new LinearLayout(context);
        listBox.setOrientation(LinearLayout.VERTICAL);
        sv.addView(listBox, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams svLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        svLp.topMargin = LauncherUi.dp(context, 10);
        sheet.addView(sv, svLp);

        final Runnable rebuild = new Runnable()
        {
            @Override public void run()
            {
                listBox.removeAllViews();
                List<LauncherBackend.ModMeta> mods = editor.mods();
                String selectedId = editor.selection();
                String q = filter.getText().toString().trim().toLowerCase(Locale.US);
                boolean hasQuery = !q.isEmpty();
                addRow(listBox, "全部 AI 译文（跨模组）", "跨所有启用模组检索最新 AI 译文", "",
                    selectedId == null || selectedId.isEmpty(), dlg);
                int shown = 0;
                for (int i = 0; i < mods.size(); i++)
                {
                    LauncherBackend.ModMeta m = mods.get(i);
                    String pid = m.packageId != null ? m.packageId : "";
                    String name = m.name != null && !m.name.isEmpty() ? m.name : pid;
                    if (hasQuery
                        && !name.toLowerCase(Locale.US).contains(q)
                        && !pid.toLowerCase(Locale.US).contains(q))
                    {
                        continue;
                    }
                    int aiFiles = counts.containsKey(pid) ? counts.get(pid).intValue() : 0;
                    String rowSub = (pid.isEmpty() ? "" : pid)
                        + (aiFiles > 0 ? (" · AI " + aiFiles + " 个文件") : " · 暂无 AI 译文（可看内置中文）");
                    addRow(listBox, name, rowSub, pid, pid.equalsIgnoreCase(selectedId), dlg);
                    shown++;
                }
                if (shown == 0 && mods.isEmpty())
                {
                    TextView none = LauncherUi.text(context,
                        "还没有可选的启用模组：请先在「模组」页启用模组并启动过一次游戏。", 12f, pal.tertiary, false);
                    none.setPadding(0, LauncherUi.dp(context, 10), 0, LauncherUi.dp(context, 6));
                    listBox.addView(none);
                }
                else if (shown == 0)
                {
                    TextView none = LauncherUi.text(context,
                        "没有匹配「" + filter.getText().toString().trim() + "」的模组", 12f, pal.tertiary, false);
                    none.setPadding(0, LauncherUi.dp(context, 10), 0, LauncherUi.dp(context, 6));
                    listBox.addView(none);
                }
            }
        };
        filter.addTextChangedListener(new TextWatcher()
        {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { }
            @Override public void afterTextChanged(Editable s) { rebuild.run(); }
        });
        rebuild.run();

        LinearLayout footer = LauncherUi.row(context);
        footer.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        footer.setPadding(0, LauncherUi.dp(context, 12), 0, 0);
        footer.addView(LauncherUi.neutralButton(context, pal, "关闭", new View.OnClickListener()
        {
            @Override public void onClick(View v) { dlg.dismiss(); }
        }));
        sheet.addView(footer);

        dlg.setContentView(sheet);
        Window w = dlg.getWindow();
        if (w != null)
        {
            w.setBackgroundDrawable(new ColorDrawable(0));
            WindowManager.LayoutParams lp = w.getAttributes();
            lp.width = (int) (context.getResources().getDisplayMetrics().widthPixels * (portrait ? 0.94f : 0.72f));
            lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
            lp.dimAmount = 0.42f;
            w.setAttributes(lp);
            w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        }
        dlg.show();
        LauncherUi.animateSheetEnter(sheet);
    }

    private void addRow(LinearLayout parent, String title, String subtitle, final String modId,
                                   boolean selected, final Dialog dlg)
    {
        if (parent.getChildCount() > 0) parent.addView(LauncherUi.insetDivider(context, pal));
        LinearLayout row = LauncherUi.row(context);
        row.setBackground(LauncherUi.tapBg(context, selected ? pal.accentTint : 0x00000000, pal.inputBg, 0, 0f));
        row.setPadding(LauncherUi.dp(context, 12), LauncherUi.dp(context, 10), LauncherUi.dp(context, 12), LauncherUi.dp(context, 10));
        row.setClickable(true);
        row.setFocusable(true);
        row.setOnClickListener(new View.OnClickListener()
        {
            @Override public void onClick(View v)
            {
                editor.select(modId, dlg);
            }
        });
        LinearLayout col = new LinearLayout(context);
        col.setOrientation(LinearLayout.VERTICAL);
        TextView tvTitle = LauncherUi.text(context, title, 13.5f, selected ? pal.accent : pal.label, selected);
        tvTitle.setSingleLine(true);
        tvTitle.setEllipsize(TextUtils.TruncateAt.END);
        col.addView(tvTitle);
        if (subtitle != null && !subtitle.isEmpty())
        {
            TextView tvSub = LauncherUi.text(context, subtitle, 10.5f, pal.tertiary, false);
            tvSub.setSingleLine(true);
            tvSub.setEllipsize(TextUtils.TruncateAt.END);
            tvSub.setPadding(0, LauncherUi.dp(context, 2), 0, 0);
            col.addView(tvSub);
        }
        row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(LauncherUi.text(context, selected ? "当前" : "选择 ›", 11.5f, selected ? pal.accent : pal.secondary, true));
        parent.addView(row);
    }

    static String status(String error, boolean loading, String progress, String modId,
                         int count, int limit, boolean aiOnly, String query)
    {
        if (error != null && !error.isEmpty())
        {
            return "检索失败：" + error;
        }
        if (loading)
        {
            return progress != null && !progress.isEmpty()
                ? ("正在检索… · " + progress)
                : "正在检索汉化 XML 词条…（模组多时首次会稍久）";
        }
        String scope = modId == null || modId.isEmpty() ? "跨模组" : "当前模组";
        return "已找到 " + count + (count >= limit ? "+" : "")
            + " 条 · " + scope + " · " + (aiOnly ? "仅 AI 补充" : "含内置中文")
            + (query != null && !query.isEmpty() ? (" · 关键词：" + query) : "");
    }
}
