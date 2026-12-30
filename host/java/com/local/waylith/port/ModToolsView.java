package com.local.waylith.port;

import android.content.Context;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.DateFormat;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

import com.local.waylith.port.LauncherBackend.DuplicateCopy;
import com.local.waylith.port.LauncherBackend.DuplicateGroup;
import com.local.waylith.port.LauncherBackend.ModpackInfo;
import com.local.waylith.port.ModToolsPresentation.DuplicateSummary;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;
import static com.local.waylith.port.LauncherUi.dp;
import static com.local.waylith.port.LauncherUi.hGap;

/** Builds the tools drawer on demand. The activity handles commands and owns the live draft. */
final class ModToolsView {
    enum Action {
        BACK, IMPORT_MODS, IMPORT_ORDER, SAVE, EXPORT, VERSION, PREP_ACTIVE, PREP_ALL,
        PRECHECK, DUPLICATES, WORKSHOP, REBUILD, UPDATE_RULES
    }

    private final Context c;
    private final LauncherUi.Palette pal;
    private final boolean phone, portrait;
    private final Consumer<Action> dispatch;

    ModToolsView(Context c, LauncherUi.Palette pal, boolean phone, boolean portrait, Consumer<Action> dispatch) {
        this.c = c;
        this.pal = pal;
        this.phone = phone;
        this.portrait = portrait;
        this.dispatch = dispatch;
    }

    private View.OnClickListener click(Action action) {
        return v -> dispatch.accept(action);
    }

    void addSection(LinearLayout parent, View section) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
        lp.bottomMargin = dp(c, 14);
        parent.addView(section, lp);
    }

    private static LinearLayout.LayoutParams weighted() {
        return new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f);
    }

    View heading(int enabled, int installed) {
        LinearLayout card = LauncherUi.glassCard(c, pal, 18f, 12f);
        LinearLayout strip = LauncherUi.row(c);
        LinearLayout meta = new LinearLayout(c);
        meta.setOrientation(LinearLayout.VERTICAL);
        meta.addView(LauncherUi.kicker(c, pal, "RIMCROW MOD MANAGER // TOOLS & MODPACKS"));
        TextView count = LauncherUi.text(c, ModToolsPresentation.counts(enabled, installed), 14.5f, pal.label, true);
        count.setPadding(0, dp(c, 4), 0, 0);
        meta.addView(count);
        strip.addView(meta, weighted());
        LinearLayout buttons = LauncherUi.row(c);
        buttons.addView(LauncherUi.goldButton(c, pal, "← 返回双栏排序", click(Action.BACK)));
        strip.addView(LauncherLayout.scrollWrap(c, buttons));
        card.addView(strip);
        return card;
    }

    View packs(List<ModpackInfo> packs, String bound, DateFormat dates, Consumer<ModpackInfo> enable,
               Consumer<ModpackInfo> export, Consumer<ModpackInfo> delete) {
        LinearLayout card = LauncherUi.groupCard(c, pal);
        LinearLayout imports = LauncherUi.row(c);
        imports.addView(LauncherUi.primaryButton(c, pal, "导模组", click(Action.IMPORT_MODS)));
        imports.addView(hGap(c, 6));
        imports.addView(LauncherUi.tintedButton(c, pal, "导排序", click(Action.IMPORT_ORDER)));
        imports.addView(hGap(c, 6));
        imports.addView(LauncherUi.neutralButton(c, pal, "存方案", click(Action.SAVE)));
        imports.addView(hGap(c, 6));
        imports.addView(LauncherUi.tintedButton(c, pal, "导出 .rml", click(Action.EXPORT)));
        card.addView(LauncherLayout.header(c, pal, phone, portrait, "01 // MODPACKS & IMPORT", "导入与排序方案", imports));
        card.addView(LauncherUi.fullDivider(c, pal));
        if (packs.isEmpty()) {
            card.addView(LauncherUi.settingRow(c, pal, "暂无保存方案", "支持导入/导出 .xml 与 .rml 排序文件", null));
        }
        for (int i = 0; i < packs.size(); i++) {
            ModpackInfo pack = packs.get(i);
            if (i > 0) card.addView(LauncherUi.insetDivider(c, pal));
            LinearLayout actions = LauncherUi.row(c);
            if (pack.isRml) {
                actions.addView(LauncherUi.tag(c, "RML", pal.inputBg, pal.secondary));
                actions.addView(hGap(c, 6));
            }
            if (!bound.isEmpty() && pack.name.equals(bound)) {
                actions.addView(LauncherUi.goldTag(c, pal, "当前"));
                actions.addView(hGap(c, 6));
            }
            actions.addView(LauncherUi.tintedButton(c, pal, "启用", v -> enable.accept(pack)));
            actions.addView(hGap(c, 6));
            actions.addView(LauncherUi.neutralButton(c, pal, "导RML", v -> export.accept(pack)));
            actions.addView(hGap(c, 6));
            actions.addView(LauncherUi.destructiveButton(c, pal, "删", v -> delete.accept(pack)));
            card.addView(LauncherUi.settingRow(c, pal, pack.name, ModToolsPresentation.packInfo(pack, dates), actions));
        }
        return card;
    }

    View preparation(String version, String status, String bundled, String installed, String loaded,
                     Runnable install) {
        LinearLayout card = LauncherUi.glassCard(c, pal, 20f, 16f);
        LinearLayout top = LauncherUi.row(c);
        top.addView(LauncherUi.kicker(c, pal, "02 // PRECOMPILE & VERIFY"), weighted());
        TextView jump = LauncherUi.goldTag(c, pal, version + " ›");
        jump.setClickable(true);
        jump.setOnClickListener(click(Action.VERSION));
        LauncherUi.attachPressMotion(jump);
        top.addView(jump);
        card.addView(top);

        TextView title = LauncherUi.text(c, "离线预编译与体检", 17.5f, pal.label, true);
        title.setPadding(0, dp(c, 6), 0, dp(c, 4));
        card.addView(title);
        TextView sub = LauncherUi.text(c, status, 12.5f, pal.secondary, false);
        sub.setPadding(0, 0, 0, dp(c, 12));
        card.addView(sub);
        String action = ModToolsPresentation.tpsAction(bundled, installed);
        card.addView(LauncherUi.settingRow(c, pal, "TPS+ · 内置 " + bundled,
                "默认目录 " + installed + " · 上次加载 " + (loaded.isEmpty() ? "暂无记录" : loaded),
                LauncherUi.neutralButton(c, pal, action, v -> LauncherUi.showAppleDialog(c,
                        "独立模组 TPS+ " + bundled,
                        "只替换默认目录中的 TPS+，旧文件会备份。是否启用由你决定。请勿与 RimTurbo 或 MP+ 同开。",
                        null, action, false, install, "取消", null))));
        card.addView(LauncherUi.vGap(c, 8));

        LinearLayout compile = LauncherUi.row(c);
        compile.addView(LauncherUi.goldButton(c, pal, "编译已启用", click(Action.PREP_ACTIVE)));
        compile.addView(hGap(c, 8));
        compile.addView(LauncherUi.tintedButton(c, pal, "全部预编译", click(Action.PREP_ALL)));
        compile.addView(hGap(c, 8));
        compile.addView(LauncherUi.tintedButton(c, pal, "模组预检", click(Action.PRECHECK)));
        card.addView(compile);
        card.addView(LauncherUi.vGap(c, 8));

        LinearLayout tools = LauncherUi.row(c);
        tools.addView(LauncherUi.neutralButton(c, pal, "重复检测", click(Action.DUPLICATES)));
        tools.addView(hGap(c, 8));
        tools.addView(LauncherUi.neutralButton(c, pal, "工坊下载 ›", click(Action.WORKSHOP)));
        tools.addView(hGap(c, 8));
        tools.addView(LauncherUi.neutralButton(c, pal, "重建已启用", click(Action.REBUILD)));
        card.addView(tools);
        return card;
    }

    View rules(RimArchoRules.RulesBundle rules) {
        LinearLayout card = LauncherUi.groupCard(c, pal);
        card.addView(LauncherUi.settingRow(c, pal, "RimArcho 智能排序规则库", ModToolsPresentation.rulesInfo(rules),
                LauncherUi.neutralButton(c, pal, "更新规则", click(Action.UPDATE_RULES))));
        return card;
    }

    View duplicates(List<DuplicateGroup> groups, DateFormat dates, Consumer<DuplicateSummary> clean,
                    BiConsumer<DuplicateGroup, DuplicateCopy> delete) {
        DuplicateSummary totals = new DuplicateSummary(groups);
        LinearLayout card = LauncherUi.groupCard(c, pal);
        String title = "检出 " + groups.size() + " 组重复模组（可释放 " + LauncherBackend.formatBytes(totals.redundantBytes) + "）";
        card.addView(LauncherLayout.header(c, pal, phone, portrait, "DUPLICATES", title,
                LauncherUi.destructiveButton(c, pal, "一键清理冗余", v -> clean.accept(totals))));
        card.addView(LauncherUi.fullDivider(c, pal));
        for (int i = 0; i < totals.visibleGroups; i++) {
            DuplicateGroup group = groups.get(i);
            if (i > 0) card.addView(LauncherUi.insetDivider(c, pal));
            LinearLayout head = LauncherUi.row(c);
            head.setPadding(dp(c, 16), dp(c, 8), dp(c, 16), dp(c, 2));
            head.addView(LauncherUi.text(c, group.displayName, 13.5f, pal.label, true), weighted());
            head.addView(LauncherUi.tag(c, group.copies.size() + " 份", pal.orangeTint, pal.orange));
            card.addView(head);
            for (DuplicateCopy copy : group.copies) {
                LinearLayout actions = LauncherUi.row(c);
                if (copy.keepRecommended) {
                    actions.addView(LauncherUi.goldTag(c, pal, "建议保留"));
                    actions.addView(hGap(c, 8));
                }
                actions.addView(LauncherUi.destructiveButton(c, pal, "删除", v -> delete.accept(group, copy)));
                card.addView(LauncherUi.settingRow(c, pal, copy.folderName, ModToolsPresentation.copyInfo(copy, dates), actions));
            }
        }
        return card;
    }
}
