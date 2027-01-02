package com.local.waylith.port;

import android.content.Context;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

/** Renders home cards. Preferences, navigation and task ownership stay with the activity. */
final class HomeControls {
    private final Context context;
    private final LauncherUi.Palette pal;

    HomeControls(Context context, LauncherUi.Palette pal) {
        this.context = context;
        this.pal = pal;
    }

    static final class Shortcut {
        final String name;
        final int icon;
        final Runnable open;

        Shortcut(String name, int icon, Runnable open) {
            this.name = name;
            this.icon = icon;
            this.open = open;
        }
    }

    View shortcuts(View poster, Runnable edit, Shortcut... items) {
        LinearLayout column = new LinearLayout(context);
        column.setOrientation(LinearLayout.VERTICAL);
        column.addView(poster);
        LinearLayout head = LauncherUi.row(context);
        head.setPadding(0, LauncherUi.dp(context, 10), 0, LauncherUi.dp(context, 6));
        head.addView(LauncherUi.text(context, "常用操作", 16, pal.label, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1));
        head.addView(LauncherUi.neutralButton(context, pal, "编辑首页", v -> edit.run()));
        column.addView(head);

        LinearLayout box = LauncherUi.glassCard(context, pal, 6, 6);
        for (int start = 0; start < items.length; start += 4) {
            if (start > 0) divider(box);
            LinearLayout row = LauncherUi.row(context);
            box.addView(row);
            for (int i = start; i < Math.min(start + 4, items.length); i++) {
                row.addView(shortcut(items[i]), new LinearLayout.LayoutParams(0, LauncherUi.dp(context, 66), 1));
            }
        }
        column.addView(box);
        return column;
    }

    private View shortcut(Shortcut item) {
        LinearLayout action = new LinearLayout(context);
        action.setOrientation(LinearLayout.VERTICAL);
        action.setGravity(Gravity.CENTER);
        int px = LauncherUi.dp(context, 21);
        ImageView icon = new ImageView(context);
        icon.setImageDrawable(new PanelIcon(item.icon, pal.accent, px));
        action.addView(icon, new LinearLayout.LayoutParams(px, px));
        action.addView(LauncherUi.vGap(context, 5));
        TextView label = LauncherUi.text(context, item.name, 12, pal.label, true);
        label.setSingleLine(true);
        label.setGravity(Gravity.CENTER);
        label.setAutoSizeTextTypeUniformWithConfiguration(9, 13, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
        action.addView(label, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, LauncherUi.dp(context, 19)));
        action.setBackground(LauncherUi.tapBg(context, 0, pal.rowPressed, 0, 12));
        action.setOnClickListener(v -> item.open.run());
        return action;
    }

    LinearLayout panel(View header) {
        LinearLayout card = LauncherUi.groupCard(context, pal);
        card.addView(header);
        card.addView(LauncherUi.fullDivider(context, pal));
        return card;
    }

    private void divider(LinearLayout card) {
        card.addView(LauncherUi.insetDivider(context, pal));
    }

    void addTools(LinearLayout card, String mode, LauncherUi.SegmentListener selectMode,
                  String status, View.OnClickListener precheck, View.OnClickListener prepare) {
        card.addView(LauncherUi.settingRow(context, pal, "芯片模式", "骁龙：原生 BC7 · 天玑：ASTC 防崩",
                LauncherUi.segmentedControl(context, pal, new String[]{"骁龙模式", "天玑模式"},
                        new String[]{LauncherBackend.CHIP_MODE_SNAPDRAGON, LauncherBackend.CHIP_MODE_DIMENSITY},
                        mode, false, selectMode)));
        divider(card);
        LinearLayout actions = LauncherUi.row(context);
        actions.addView(LauncherUi.neutralButton(context, pal, "预检", precheck));
        actions.addView(LauncherUi.hGap(context, 8));
        actions.addView(LauncherUi.primaryButton(context, pal, "立即预编译", prepare));
        String detail = status.isEmpty() ? "只处理已保存的启用列表，自动跳过已完成项" : status;
        card.addView(LauncherUi.settingRow(context, pal, "离线模组预编译", detail, actions));
        divider(card);
    }

    void addAdvanced(LinearLayout card, String runtime, View.OnClickListener advanced) {
        card.addView(LauncherUi.settingRow(context, pal, "高级功能与引擎调优",
                runtime + " · 热点重编译 / 进程 / 帧率调度",
                LauncherUi.tintedButton(context, pal, "高级设置 ›", advanced)));
        divider(card);
    }

    void addCloud(LinearLayout card, View.OnClickListener download, View.OnClickListener upload) {
        LinearLayout actions = LauncherUi.row(context);
        actions.addView(LauncherUi.tintedButton(context, pal, "下载", download));
        actions.addView(LauncherUi.hGap(context, 8));
        actions.addView(LauncherUi.tintedButton(context, pal, "上传", upload));
        card.addView(LauncherUi.settingRow(context, pal, "手动同步", "传输前请核对存档时间", actions));
    }

    void addWorkshop(LinearLayout card, int updates, boolean running, String account, View.OnClickListener open) {
        String summary;
        if (updates > 0) summary = "发现 " + updates + " 个已装工坊模组有更新，点击前往一键更新";
        else if (!running) summary = "登录 Steam，浏览合集与下载模组";
        else if (!TextUtils.isEmpty(account)) summary = "已登录 " + account + " · 独立进程运行中";
        else summary = "独立 :workshop 后台进程运行中";
        View button = updates > 0
                ? LauncherUi.goldButton(context, pal, "更新 (" + updates + ") ›", open)
                : LauncherUi.tintedButton(context, pal, "工坊下载 ›", open);
        card.addView(LauncherUi.settingRow(context, pal, "Steam 创意工坊下载", summary, button));
        divider(card);
    }

    void addLog(LinearLayout card, String detail, View.OnClickListener open) {
        card.addView(LauncherUi.settingRow(context, pal, "AI 红字日志排错", detail,
                LauncherUi.neutralButton(context, pal, "一键排错 ›", open)));
        divider(card);
    }

    void addTheme(LinearLayout card, LauncherUi.SegmentListener select) {
        String detail = pal.ba ? "当前：夏莱 · " + (pal.dark ? "普拉娜（暗色）" : "阿罗娜（浅色）")
                : pal.gemini ? "当前：双子星（支持明暗配色切换）" : "当前：默认极简（可选双子星 / 夏莱 BA）";
        card.addView(LauncherUi.settingRow(context, pal, "界面主题", detail,
                LauncherUi.segmentedControl(context, pal, new String[]{"默认极简", "双子星", "夏莱 · BA"},
                        new String[]{"default", "gemini", "ba"}, pal.uiStyle, false, select)));
        divider(card);
    }

    private LinearLayout actions(boolean portrait, TextView... buttons) {
        LinearLayout row = LauncherUi.row(context);
        for (TextView button : buttons) {
            if (portrait) {
                int x = LauncherUi.dp(context, 9);
                int y = LauncherUi.dp(context, 5.5f);
                button.setTextSize(11.5f);
                button.setPadding(x, y, x, y);
            }
            if (row.getChildCount() > 0) row.addView(LauncherUi.hGap(context, 5));
            row.addView(button);
        }
        return row;
    }

    void addWallpaper(LinearLayout card, boolean portrait, boolean custom, String detail,
                      View.OnClickListener pick, View.OnClickListener edit) {
        TextView presets = LauncherUi.neutralButton(context, pal, "切换壁纸 ›", pick);
        TextView customize = LauncherUi.tintedButton(context, pal, custom ? "调整" : "导入", edit);
        card.addView(LauncherUi.settingRow(context, pal, "启动器背景图", detail,
                actions(portrait, customize, presets)));
        divider(card);
    }

    void addSplash(LinearLayout card, boolean portrait, boolean scroll, boolean enabled,
                   String style, String text, View.OnClickListener choose, View.OnClickListener preview,
                   View.OnClickListener edit, Runnable toggle) {
        LinearLayout row = actions(portrait,
                LauncherUi.neutralButton(context, pal, "样式", choose),
                LauncherUi.tintedButton(context, pal, "预览", preview),
                LauncherUi.neutralButton(context, pal, "文案", edit));
        row.addView(LauncherUi.hGap(context, 7));
        row.addView(LauncherUi.appleSwitch(context, pal, enabled, toggle));
        card.addView(LauncherUi.settingRow(context, pal, "启动动画（" + ThemeLabels.splashLabel(style) + "）",
                text, scroll ? LauncherLayout.scrollWrap(context, row) : row));
    }

    static final class TranslationStatus {
        final TextView headline, detail;
        final ProgressBar progress;

        TranslationStatus(TextView headline, ProgressBar progress, TextView detail) {
            this.headline = headline;
            this.progress = progress;
            this.detail = detail;
        }
    }

    TranslationStatus addRunningTranslation(LinearLayout card, String title, int percent, String status,
                                             View.OnClickListener open, View.OnClickListener stop) {
        LinearLayout body = new LinearLayout(context);
        body.setOrientation(LinearLayout.VERTICAL);
        int y = LauncherUi.dp(context, 12);
        body.setPadding(LauncherUi.dp(context, 18), y, LauncherUi.dp(context, 16), y);
        LinearLayout line = LauncherUi.row(context);
        TextView headline = LauncherUi.text(context, title, 14f, pal.label, true);
        line.addView(headline, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        line.addView(LauncherUi.tintedButton(context, pal, "详情", open));
        line.addView(LauncherUi.hGap(context, 6));
        line.addView(LauncherUi.destructiveButton(context, pal, "停止", stop));
        body.addView(line);
        body.addView(LauncherUi.vGap(context, 8));
        ProgressBar progress = LauncherUi.appleProgressBar(context, pal);
        progress.setProgress(percent);
        body.addView(progress, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                LauncherUi.dp(context, 6)));
        body.addView(LauncherUi.vGap(context, 6));
        TextView detail = LauncherUi.text(context, status, 12f, pal.secondary, false);
        detail.setSingleLine(true);
        detail.setEllipsize(TextUtils.TruncateAt.END);
        body.addView(detail);
        card.addView(body);
        return new TranslationStatus(headline, progress, detail);
    }

    void addTranslation(LinearLayout card, String summary, View.OnClickListener start, View.OnClickListener open) {
        String detail = summary.isEmpty() ? "点击启动后可立刻进游戏，后台持续补全全部英文模组" : summary;
        LinearLayout row = LauncherUi.row(context);
        TextView button = LauncherUi.goldButton(context, pal, "后台全部汉化", start);
        LauncherUi.attachLeadingSparkle(context, button, 12.5f, false, false, pal.goldInk);
        row.addView(button);
        row.addView(LauncherUi.hGap(context, 8));
        row.addView(LauncherUi.neutralButton(context, pal, "配置", open));
        card.addView(LauncherUi.settingRow(context, pal, "游玩期后台汉化", detail, row));
    }

    void addResources(LinearLayout card, String cache, View.OnClickListener textures, View.OnClickListener browse) {
        divider(card);
        card.addView(LauncherUi.settingRow(context, pal, "贴图优化与异常修复",
                "缩小独立 PNG，跳过遮罩组· 贴图缓存 " + cache,
                LauncherUi.tintedButton(context, pal, "前往优化 ›", textures)));
        divider(card);
        card.addView(LauncherUi.settingRow(context, pal, "目录与文件位置", "查看本体、模组、存档与排序快照目录",
                LauncherUi.neutralButton(context, pal, "打开目录", browse)));
    }
}
