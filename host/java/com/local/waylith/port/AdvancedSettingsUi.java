package com.local.waylith.port;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import java.util.List;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Locale;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;

/** View factory scoped to a single advanced settings tab build. */
final class AdvancedSettingsUi {
    private final Context context;
    private final LauncherUi.Palette pal;
    private final boolean phone;

    AdvancedSettingsUi(Context context, LauncherUi.Palette pal, boolean phone) {
        this.context = context;
        this.pal = pal;
        this.phone = phone;
    }

    LinearLayout section()
    {
        LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);
        int bgCol = pal.ba
            ? (pal.dark ? 0xFF141827 : 0xFFEAF4FB)
            : (pal.gemini
                ? (pal.dark ? 0xFF161731 : 0xFFF0EEF9)
                : (pal.dark ? 0xFF141310 : 0xFFF3EFE6));
        card.setBackground(LauncherUi.roundRect(context, bgCol, pal.separator, 14f));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = LauncherUi.dp(context, 10);
        card.setLayoutParams(lp);
        return card;
    }

    LinearLayout segment(AdvancedOptions options, String cur, LauncherUi.SegmentListener listener) {
        return segment(options, cur, null, listener);
    }

    LinearLayout segment(AdvancedOptions options, String cur, boolean[] blocked,
                         LauncherUi.SegmentListener listener)
    {
        String subtitle = options.subtitle;
        LinearLayout r = new LinearLayout(context);
        r.setOrientation(LinearLayout.VERTICAL);
        int hPad = LauncherUi.dp(context, phone ? 13 : 16);
        int vPad = LauncherUi.dp(context, phone ? 10 : 11);
        r.setPadding(hPad, vPad, hPad, vPad);
        r.addView(LauncherUi.text(context, options.title, phone ? 14f : 14.5f, pal.label, false));
        if (subtitle != null && !subtitle.isEmpty())
        {
            TextView sub = LauncherUi.text(context, subtitle, phone ? 11.5f : 12f, pal.tertiary, false);
            sub.setPadding(0, LauncherUi.dp(context, 3), 0, 0);
            r.addView(sub);
        }
        LinearLayout seg = LauncherUi.segmentedControl(context, pal, options.labels(), options.values(), cur, true, blocked, listener);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = LauncherUi.dp(context, 8);
        r.addView(seg, slp);
        return r;
    }

    private LinearLayout.LayoutParams fullWidth(int bottomDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = LauncherUi.dp(context, bottomDp);
        return lp;
    }

    void addGuardNotice(LinearLayout box, boolean dimensity) {
        LinearLayout banner = LauncherUi.row(context);
        banner.setBackground(LauncherUi.roundRect(context, pal.accentTint, pal.accent, 11f));
        int x = LauncherUi.dp(context, 12);
        int y = LauncherUi.dp(context, 8);
        banner.setPadding(x, y, x, y);
        String text = dimensity ? "天玑模式已保护 · 引擎调优可切换或解锁" : "骁龙模式已保护 · 引擎调优可切换或解锁";
        banner.addView(LauncherUi.text(context, text, 11.5f, pal.accent, true));
        box.addView(banner, fullWidth(8));
    }

    void addRuntimeProfile(LinearLayout box, String profile, String label, String details,
                           boolean blockFastBal, LauncherUi.SegmentListener select) {
        LinearLayout summaryBox = new LinearLayout(context);
        summaryBox.setOrientation(LinearLayout.VERTICAL);
        summaryBox.setBackground(LauncherUi.roundRect(context, pal.inputBg, 0, 12f));
        int x = LauncherUi.dp(context, 12);
        int y = LauncherUi.dp(context, 10);
        summaryBox.setPadding(x, y, x, y);
        summaryBox.addView(LauncherUi.text(context, "当前运行配置：" + label + "（" + details + "）",
                12.5f, pal.label, true));
        LinearLayout.LayoutParams presetParams = fullWidth(0);
        presetParams.topMargin = LauncherUi.dp(context, 8);
        summaryBox.addView(LauncherUi.segmentedControl(context, pal,
                new String[] { "极速进菜单", "均衡热点", "省内存稳定" },
                new String[] { "fast", "balanced", "lowmem" },
                profile, true, new boolean[] { blockFastBal, blockFastBal, false }, select), presetParams);
        TextView presetExplain = LauncherUi.text(context,
            "• 极速：关 TieredPGO 加快进菜单；Gen0 64M(低配32M) · 16G+ 堆不限 / ≤12G 封顶3.25G / ≤8G 封顶2.25G · 冷贴图10分\n"
            + "• 均衡（推荐）：开 PGO 保后期 TPS；Gen0 64M(低配32M) · GC0(中低配5/7) · 16G+ 堆不限 / 未知或≤12G 封顶防爆 · 冷贴图10分\n"
            + "• 省内存防杀：关 PGO · GC7~9 强压缩 · Gen0 32M(极低配24M) · 堆顶 1.88G/2.5G/4G · 冷贴图4分 · 临时池16",
            11f, pal.secondary, false);
        presetExplain.setLineSpacing(LauncherUi.dp(context, 2), 1f);
        presetExplain.setPadding(0, LauncherUi.dp(context, 8), 0, 0);
        summaryBox.addView(presetExplain);
        box.addView(summaryBox, fullWidth(10));
    }

    private View switchRow(String title, String detail, boolean checked, Runnable onToggle) {
        return LauncherUi.settingRow(context, pal, title, detail,
                LauncherUi.appleSwitch(context, pal, checked, onToggle));
    }

    View tieredPgo(boolean checked, Runnable onToggle) {
        return switchRow("热点重编译 (Tiered PGO)",
                "二次优化高频路径，后期 TPS 提升约 9%，首进菜单慢约 5-8 秒", checked, onToggle);
    }

    View quickJitLoops(boolean checked, Runnable onToggle) {
        return switchRow("循环快速 JIT (QuickJitForLoops)",
                "含循环方法优先快速编译再按需升阶，减轻读档期顿卡", checked, onToggle);
    }

    View multicoreJit(boolean checked, boolean locked, Runnable onToggle) {
        return switchRow("多核 JIT 预热 (startup.mcj)",
                locked ? "安卓端无加速，已锁定关闭" : "下次启动利用空余核心提前异步编译", checked, onToggle);
    }

    interface ProcessActions {
        void refresh();
        void trimIdle();
        void returnToGame();
        void confirmEndGame();
        void clearThumbnails();
        void stopProcess(LauncherBackend.ProcessStatusInfo process);
    }

    LinearLayout addProcessMonitor(LinearLayout box, List<LauncherBackend.ProcessStatusInfo> processes,
                                   long availableMb, boolean gameReady, ProcessActions actions) {
        LinearLayout summary = new LinearLayout(context);
        summary.setOrientation(LinearLayout.VERTICAL);
        summary.setBackground(LauncherUi.roundRect(context, pal.inputBg, 0, 12f));
        int x = LauncherUi.dp(context, 12);
        int y = LauncherUi.dp(context, 10);
        summary.setPadding(x, y, x, y);
        summary.addView(LauncherUi.text(context, ProcessPresentation.summary(processes, availableMb),
                12.5f, pal.label, true));
        LinearLayout buttons = LauncherUi.row(context);
        TextView refresh = LauncherUi.neutralButton(context, pal, "刷新状态", v -> actions.refresh());
        TextView trim = LauncherUi.tintedButton(context, pal, "释放闲置进程与缓存", v -> actions.trimIdle());
        refresh.setTextSize(12f);
        trim.setTextSize(12f);
        buttons.addView(refresh, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.9f));
        buttons.addView(LauncherUi.hGap(context, 8));
        buttons.addView(trim, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.3f));
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rowParams.topMargin = LauncherUi.dp(context, 8);
        summary.addView(buttons, rowParams);
        LinearLayout.LayoutParams summaryParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        summaryParams.bottomMargin = LauncherUi.dp(context, 10);
        box.addView(summary, summaryParams);

        box.addView(LauncherUi.groupLabel(context, pal, "实时进程监控"));
        LinearLayout card = section();
        for (int i = 0; i < processes.size(); i++) {
            LauncherBackend.ProcessStatusInfo process = processes.get(i);
            if (i > 0) card.addView(LauncherUi.insetDivider(context, pal));
            card.addView(LauncherUi.settingRow(context, pal, process.role, ProcessPresentation.subtitle(process),
                    processControls(process, gameReady, actions)));
        }
        return card;
    }

    private View processControls(LauncherBackend.ProcessStatusInfo process, boolean gameReady, ProcessActions actions) {
        switch (ProcessPresentation.controls(process)) {
            case GAME:
                LinearLayout buttons = LauncherUi.row(context);
                if (gameReady) {
                    buttons.addView(processButton(LauncherUi.tintedButton(context, pal, "回到", v -> actions.returnToGame())));
                    buttons.addView(LauncherUi.hGap(context, 6));
                }
                buttons.addView(processButton(LauncherUi.destructiveButton(context, pal, "结束", v -> actions.confirmEndGame())));
                return buttons;
            case CACHE:
                return processButton(LauncherUi.neutralButton(context, pal, "清缓存", v -> actions.clearThumbnails()));
            case STOP:
                return processButton(LauncherUi.destructiveButton(context, pal, "停止", v -> actions.stopProcess(process)));
            default:
                return LauncherUi.tag(context, "待机", pal.inputBg, pal.tertiary);
        }
    }

    private TextView processButton(TextView button) {
        button.setTextSize(11.5f);
        int x = LauncherUi.dp(context, 10);
        int y = LauncherUi.dp(context, 5.5f);
        button.setPadding(x, y, x, y);
        return button;
    }

    void addTranslationTask(LinearLayout card, int percent, String status, View.OnClickListener stop) {
        card.addView(LauncherUi.insetDivider(context, pal));
        TextView button = processButton(LauncherUi.destructiveButton(context, pal, "停止", stop));
        card.addView(LauncherUi.settingRow(context, pal, "后台 AI 汉化任务",
                "总进度 " + percent + "% · " + status, button));
    }

    /** Touch and HUD controls only. The host still performs all configuration reads and writes. */
    LinearLayout touchSection(boolean compatOn, BiFunction<String, String, String> read,
                              BiConsumer<String, String> change) {
        LinearLayout card = section();
        String mode = read.apply("inputMode", "auto").toLowerCase(Locale.US);
        card.addView(segment(AdvancedOptions.INPUT_MODE, AdvancedOptions.INPUT_MODE.valueOr(mode, "auto"),
                value -> change.accept("inputMode", value)));
        AdvancedOptions scale = AdvancedOptions.gizmoScale(compatOn);
        card.addView(LauncherUi.insetDivider(context, pal));
        card.addView(segment(scale, scale.valueOr(read.apply("gizmoScale", "100"), "100"),
                value -> change.accept("gizmoScale", value)));
        AdvancedOptions rows = AdvancedOptions.gizmoRows(compatOn);
        card.addView(LauncherUi.insetDivider(context, pal));
        card.addView(segment(rows, rows.valueOr(read.apply("gizmoRows", "2"), "2"),
                value -> change.accept("gizmoRows", value)));

        touchSwitch(card, "tapAssist", !"0".equals(read.apply("tapAssist", "1")),
                "小按钮触控容错辅助 (tapAssist)",
                "自动扩大细小图标与关闭叉号的真实点按热区", change);
        touchSwitch(card, "tapSteady", !"0".equals(read.apply("tapSteady", "1")),
                "防手抖点击去误触 (tapSteady)",
                "手指轻微滑动时避免误识别为拖拽", change);
        touchSwitch(card, "searchFocusOnTap", !"0".equals(read.apply("searchFocusOnTap", "1")),
                "仅点击搜索栏时弹软键盘 (searchFocusOnTap)",
                "防止打开工作台清单或设定窗口时自动顶出手机输入法", change);
        touchSwitch(card, "worldConfirm", !"0".equals(read.apply("worldConfirm", "1"))
            && !"false".equalsIgnoreCase(read.apply("worldConfirm", "1")),
                "大地图交互二次确认 (worldConfirm)",
                "减少手机误触派出远行队或错点世界格子", change);
        touchSwitch(card, "listTouch", !"0".equals(read.apply("listTouch", "1")),
                "游戏内列表触摸惯性滚动 (listTouch)",
                "物品清单与殖民者工作表支持手指直接滑动惯性", change);
        touchSwitch(card, "squadTaps", "1".equals(read.apply("squadTaps", "0")),
                "编组多选点触增强 (squadTaps)",
                "触屏便捷点选/框选多名征召殖民者", change);
        touchSwitch(card, "keyWheel", !"0".equals(read.apply("keyWheel", "1"))
            && !"false".equalsIgnoreCase(read.apply("keyWheel", "1")),
                "虚拟快捷轮盘 / 键位栏 (keyWheel)",
                "控制游戏内悬浮快捷按键轮盘显示（与 Shift/空格 组合键）", change);
        String wheel = "wheel".equals(read.apply("keyWheelMode", "wheel")) ? "wheel" : "flat";
        card.addView(LauncherUi.insetDivider(context, pal));
        card.addView(segment(AdvancedOptions.KEY_WHEEL, wheel, value -> change.accept("keyWheelMode", value)));

        touchSwitch(card, "mouseButtons", !"0".equals(read.apply("mouseButtons", "1"))
            && !"false".equalsIgnoreCase(read.apply("mouseButtons", "1")),
                "屏幕虚拟鼠标左右键 (mouseButtons)",
                "触屏快捷发送左键点选与右键下令", change);
        touchSwitch(card, "rightHudLink", !"0".equals(read.apply("rightHudLink", "1"))
            && !"false".equalsIgnoreCase(read.apply("rightHudLink", "1")),
                "右下角 HUD 联动缩放 (rightHudLink)",
                "开启则时间控制与日期/天气/警报栏同步缩放，关闭可分别独立缩放"
                + (compatOn ? "（当前已开启兼容模式，此项暂不生效）" : ""), change);
        touchSwitch(card, "rightHudBacking", !"0".equals(read.apply("rightHudBacking", "1"))
            && !"false".equalsIgnoreCase(read.apply("rightHudBacking", "1")),
                "右下角 HUD 暗色衬底板 (rightHudBacking)",
                "在雪地或沙漠等亮色地形上增加半透明底板以提升图标对比度"
                + (compatOn ? "（当前已开启兼容模式，此项暂不生效）" : ""), change);
        return card;
    }

    private void touchSwitch(LinearLayout card, String key, boolean enabled, String title, String description,
                             BiConsumer<String, String> change) {
        card.addView(LauncherUi.insetDivider(context, pal));
        card.addView(LauncherUi.settingRow(context, pal, title, description,
                LauncherUi.appleSwitch(context, pal, enabled, () -> change.accept(key, enabled ? "0" : "1"))));
    }
}
