package com.local.waylith.port;

import android.content.Context;
import android.text.TextUtils;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import java.util.function.Consumer;
import com.local.waylith.port.LauncherBackend.EditableTranslationItem;

/** Renders workbench controls and results. All actions are dispatched to the host. */
final class AiWorkbenchViews {
    private AiWorkbenchViews() {}

    static TextView addStatus(Context context, LauncherUi.Palette pal, LinearLayout card, String message) {
        TextView status = LauncherUi.text(context, message, 11.5f, pal.secondary, false);
        status.setPadding(LauncherUi.dp(context, 16), LauncherUi.dp(context, 8),
                LauncherUi.dp(context, 16), LauncherUi.dp(context, 2));
        card.addView(status);
        return status;
    }

    static ProgressBar addProgress(Context context, LauncherUi.Palette pal, LinearLayout card, int percent) {
        ProgressBar bar = LauncherUi.appleProgressBar(context, pal);
        bar.setIndeterminate(percent < 0);
        if (percent >= 0) bar.setProgress(percent);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = lp.rightMargin = LauncherUi.dp(context, 16);
        card.addView(bar, lp);
        return bar;
    }

    static void addScope(Context context, LauncherUi.Palette pal, LinearLayout card, AiWorkbenchScope scope,
                         View.OnClickListener pick, LauncherUi.SegmentListener change) {
        card.addView(LauncherUi.settingRow(context, pal, "筛选模组", scope.label,
                LauncherUi.tintedButton(context, pal, scope.selected ? "切换模组" : "选定模组", pick)));
        if (!scope.selected) return;

        card.addView(LauncherUi.insetDivider(context, pal));
        card.addView(LauncherUi.settingRow(context, pal, "条目来源过滤", scope.sourceLabel(),
                LauncherUi.segmentedControl(context, pal,
                        new String[] { "仅 AI 补充", "含内置中文" },
                        new String[] { "ai", "all" }, scope.aiOnly ? "ai" : "all", false, change)));
    }

    static void addSearch(Context context, LauncherUi.Palette pal, LinearLayout card,
                          String initialQuery, int glossarySize, Consumer<String> search,
                          View.OnClickListener clear, View.OnClickListener add) {
        card.addView(LauncherUi.insetDivider(context, pal));
        LinearLayout box = new LinearLayout(context);
        box.setOrientation(LinearLayout.VERTICAL);
        int x = LauncherUi.dp(context, 16);
        box.setPadding(x, LauncherUi.dp(context, 12), x, LauncherUi.dp(context, 14));
        EditText query = LauncherUi.input(context, pal,
                "搜 Key / 中文译文 / 英文原文 / 模组名，多个词用空格（例：weapon 武器）", initialQuery, false);
        box.addView(query, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        box.addView(LauncherUi.vGap(context, 10));

        LinearLayout buttons = LauncherUi.row(context);
        buttons.addView(LauncherUi.primaryButton(context, pal, "检索词条",
                v -> search.accept(query.getText().toString().trim())));
        buttons.addView(LauncherUi.hGap(context, 6));
        buttons.addView(LauncherUi.neutralButton(context, pal, "清空", clear));
        buttons.addView(LauncherUi.flexSpacer(context));
        buttons.addView(LauncherUi.goldButton(context, pal, "+ 手动词条", add));
        box.addView(buttons);
        card.addView(box);

        card.addView(LauncherUi.insetDivider(context, pal));
        LinearLayout tip = new LinearLayout(context);
        tip.setOrientation(LinearLayout.VERTICAL);
        tip.setPadding(x, LauncherUi.dp(context, 10), x, LauncherUi.dp(context, 12));
        tip.addView(LauncherUi.text(context, AiWorkbenchScope.glossaryHint(glossarySize),
                11.5f, pal.secondary, false));
        card.addView(tip);
    }

    static void appendEntries(Context context, LauncherUi.Palette pal, LinearLayout listCard,
                              AiWorkbenchEntries page, View.OnClickListener retry,
                              View.OnClickListener includeBuiltIn, View.OnClickListener add,
                              Consumer<EditableTranslationItem> edit, View.OnClickListener more) {
        switch (page.state) {
            case LOADING:
                listCard.addView(LauncherUi.settingRow(context, pal, page.message, page.detail, null));
                return;
            case ERROR:
                listCard.addView(LauncherUi.settingRow(context, pal, page.message, page.detail,
                        LauncherUi.tintedButton(context, pal, "重试", retry)));
                return;
            case EMPTY:
                LinearLayout actions = LauncherUi.row(context);
                if (page.offerBuiltIn) {
                    actions.addView(LauncherUi.tintedButton(context, pal, "切到含内置中文", includeBuiltIn));
                    actions.addView(LauncherUi.hGap(context, 8));
                }
                actions.addView(LauncherUi.neutralButton(context, pal, "重试", retry));
                actions.addView(LauncherUi.hGap(context, 8));
                actions.addView(LauncherUi.goldButton(context, pal, "+ 新增词条", add));
                listCard.addView(LauncherUi.settingRow(context, pal, page.message, page.detail, actions));
                return;
            case RESULTS:
                for (int i = 0; i < page.visible; i++) {
                    if (i > 0) listCard.addView(LauncherUi.insetDivider(context, pal));
                    listCard.addView(entryRow(context, pal, page.itemAt(i), edit));
                }
                if (page.hasMore()) {
                    listCard.addView(LauncherUi.insetDivider(context, pal));
                    listCard.addView(LauncherUi.settingRow(context, pal, page.message, page.detail,
                            LauncherUi.tintedButton(context, pal, "再显示 80 条", more)));
                }
        }
    }

    private static LinearLayout entryRow(Context context, LauncherUi.Palette pal,
                                         EditableTranslationItem item, Consumer<EditableTranslationItem> edit) {
        LinearLayout rowBox = new LinearLayout(context);
        rowBox.setOrientation(LinearLayout.VERTICAL);
        rowBox.setPadding(LauncherUi.dp(context, 16), LauncherUi.dp(context, 11), LauncherUi.dp(context, 16), LauncherUi.dp(context, 11));
        rowBox.setBackground(LauncherUi.tapBg(context, 0x00000000, pal.inputBg, 0, 0f));
        rowBox.setClickable(true);
        rowBox.setFocusable(true);
        rowBox.setOnClickListener(v -> edit.accept(item));

        LinearLayout top = LauncherUi.row(context);
        TextView tvKey = LauncherUi.text(context, item.key, 13f, pal.label, true);
        tvKey.setSingleLine(true);
        tvKey.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        top.addView(tvKey, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        top.addView(LauncherUi.hGap(context, 6));
        if (item.skipped)
        {
            top.addView(LauncherUi.tag(context, "已保留英文", pal.orangeTint, pal.orange));
            top.addView(LauncherUi.hGap(context, 4));
        }
        top.addView(item.fromAiFile
            ? LauncherUi.tag(context, "AI 译文", pal.accentTint, pal.accent)
            : LauncherUi.tag(context, "内置中文", pal.greenTint, pal.green));
        rowBox.addView(top);

        String metaText = (item.modName != null && !item.modName.isEmpty() ? (item.modName + " · ") : "")
            + item.scope;
        TextView tvMeta = LauncherUi.text(context, metaText, 11f, pal.tertiary, false);
        tvMeta.setSingleLine(true);
        tvMeta.setEllipsize(TextUtils.TruncateAt.END);
        tvMeta.setPadding(0, LauncherUi.dp(context, 2), 0, 0);
        rowBox.addView(tvMeta);

        String cnPreview = item.translatedText != null ? item.translatedText : "";
        TextView tvCn = LauncherUi.text(context, cnPreview, 13f, pal.secondary, false);
        tvCn.setMaxLines(2);
        tvCn.setEllipsize(TextUtils.TruncateAt.END);
        tvCn.setPadding(0, LauncherUi.dp(context, 4), 0, 0);
        rowBox.addView(tvCn);

        if (item.sourceText != null && !item.sourceText.isEmpty())
        {
            TextView tvEn = LauncherUi.text(context, "EN: " + item.sourceText, 11.5f, pal.tertiary, false);
            tvEn.setMaxLines(2);
            tvEn.setEllipsize(TextUtils.TruncateAt.END);
            tvEn.setPadding(0, LauncherUi.dp(context, 2), 0, 0);
            rowBox.addView(tvEn);
        }
        return rowBox;
    }
}
