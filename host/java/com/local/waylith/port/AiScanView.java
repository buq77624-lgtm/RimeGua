package com.local.waylith.port;

import android.content.Context;
import android.text.TextUtils;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import java.util.List;
import java.util.function.Consumer;
import com.local.waylith.port.LauncherBackend.ModTranslationStatus;

/** Renders the scan card from existing data. The host owns jobs and all translation inputs. */
final class AiScanView {
    private AiScanView() {}

    static int visibleRows(int count, boolean expanded) {
        return expanded ? count : Math.min(30, count);
    }

    static String summary(ModTranslationStatus item) {
        return "英文 " + item.totalSourceEntries + " · 待补 " + item.missingEntriesCount;
    }

    private static LinearLayout strip(Context c) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        int x = LauncherUi.dp(c, 16), y = LauncherUi.dp(c, 12);
        box.setPadding(x, y, x, y);
        return box;
    }

    static final class Progress {
        final TextView headline, subline;
        final ProgressBar bar;

        Progress(Context c, LauncherUi.Palette p, LinearLayout card, boolean translating,
                 String title, int percent, String status) {
            LinearLayout box = strip(c);
            int color = translating ? (p.dark ? 0x1A30D158 : 0x16248A3D) : p.accentTint;
            box.setBackground(LauncherUi.roundRect(c, color, 0, 0f));
            LinearLayout row = LauncherUi.row(c);
            headline = LauncherUi.text(c, title, 13.5f, p.label, true);
            row.addView(headline, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(translating ? LauncherUi.tag(c, "边玩边译", p.greenTint, p.green)
                    : LauncherUi.tag(c, "进行中", p.card, p.accent));
            box.addView(row);
            box.addView(LauncherUi.vGap(c, 8));
            bar = LauncherUi.appleProgressBar(c, p);
            bar.setProgress(translating ? percent : Math.max(0, Math.min(100, percent)));
            box.addView(bar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, LauncherUi.dp(c, 6)));
            box.addView(LauncherUi.vGap(c, 6));
            subline = LauncherUi.text(c, status, 11.5f, p.secondary, false);
            subline.setSingleLine(true);
            subline.setEllipsize(TextUtils.TruncateAt.END);
            box.addView(subline);
            card.addView(box);
        }
    }

    static void addSummary(Context c, LauncherUi.Palette p, LinearLayout card, String lastSummary) {
        LinearLayout box = strip(c);
        String title = lastSummary.isEmpty() ? "支持游玩时在后台持续全部汉化" : lastSummary;
        box.addView(LauncherUi.text(c, title, 12.5f, p.label, true));
        TextView tip = LauncherUi.text(c, "点「后台全部汉化」后即可立刻点右上角「开始游戏」边玩边译；每完成一个模组自动保存，下次启动游戏即生效。",
                11.5f, p.tertiary, false);
        tip.setPadding(0, LauncherUi.dp(c, 3), 0, 0);
        box.addView(tip);
        card.addView(box);
    }

    static void addRows(Context c, LauncherUi.Palette p, LinearLayout card, List<ModTranslationStatus> items,
                        boolean expanded, Consumer<ModTranslationStatus> edit,
                        Consumer<ModTranslationStatus> translate, Runnable expand) {
        if (items.isEmpty()) {
            card.addView(LauncherUi.settingRow(c, p, "尚未扫描明细列表",
                    "可直接点「后台全部汉化」自动扫描并逐个翻译，或先点「扫描缺失」预览列表", null));
            return;
        }
        int limit = visibleRows(items.size(), expanded);
        int x = LauncherUi.dp(c, 10), y = LauncherUi.dp(c, 5.5f);
        for (int i = 0; i < limit; i++) {
            ModTranslationStatus item = items.get(i);
            if (i > 0) card.addView(LauncherUi.insetDivider(c, p));
            LinearLayout right = LauncherUi.row(c);
            right.addView(LauncherUi.tag(c, "缺 " + item.missingEntriesCount, p.orangeTint, p.orange));
            right.addView(LauncherUi.hGap(c, 6));
            TextView button = LauncherUi.neutralButton(c, p, "编辑", v -> edit.accept(item));
            button.setTextSize(11.5f);
            button.setPadding(x, y, x, y);
            right.addView(button);
            right.addView(LauncherUi.hGap(c, 6));
            right.addView(LauncherUi.tintedButton(c, p, "后台补全", v -> translate.accept(item)));
            card.addView(LauncherUi.settingRow(c, p, item.mod.name, summary(item), right));
        }
        if (items.size() > limit) {
            card.addView(LauncherUi.insetDivider(c, p));
            card.addView(LauncherUi.settingRow(c, p, "还有 " + (items.size() - limit) + " 个待汉化模组",
                    "「后台全部汉化」会自动涵盖全部 " + items.size() + " 个模组",
                    LauncherUi.neutralButton(c, p, "展开全部", v -> expand.run())));
        }
    }
}
