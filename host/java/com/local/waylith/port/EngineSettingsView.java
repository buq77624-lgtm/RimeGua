package com.local.waylith.port;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Locale;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;
import java.util.function.Supplier;
import com.local.waylith.port.EngineMemoryLimits.Choice;

/** Built once per engine tab. The host owns storage, device policy and confirmations. */
final class EngineSettingsView {
    private final Context context;
    private final LauncherUi.Palette pal;
    private final AdvancedSettingsUi ui;
    private final BiFunction<String, String, String> read;
    private final BiConsumer<String, String> change;

    EngineSettingsView(Context context, LauncherUi.Palette pal, AdvancedSettingsUi ui,
                       BiFunction<String, String, String> read, BiConsumer<String, String> change) {
        this.context = context;
        this.pal = pal;
        this.ui = ui;
        this.read = read;
        this.change = change;
    }

    private void divider(LinearLayout card) {
        card.addView(LauncherUi.insetDivider(context, pal));
    }

    private View option(AdvancedOptions choices, String key, String fallback) {
        String selected = choices.valueOr(read.apply(key, fallback), fallback);
        return ui.segment(choices, selected, value -> change.accept(key, value));
    }

    private View toggle(String key, boolean on, String title, String subtitle) {
        return LauncherUi.settingRow(context, pal, title, subtitle,
                LauncherUi.appleSwitch(context, pal, on, () -> change.accept(key, on ? "0" : "1")));
    }

    // Some legacy keys accept boolean words. Numeric-only keys keep their original rules.
    private boolean enabledByDefault(String key) {
        return !"0".equals(read.apply(key, "1")) && !"false".equalsIgnoreCase(read.apply(key, "1"));
    }

    private boolean disabledByDefault(String key) {
        return "1".equals(read.apply(key, "0")) || "true".equalsIgnoreCase(read.apply(key, "0"));
    }

    LinearLayout display(boolean compat, boolean[] blockedIcons, LauncherUi.SegmentListener selectIcons) {
        LinearLayout card = ui.section();
        card.addView(option(AdvancedOptions.FRAME_RATE, "frameRate", "60"));
        divider(card);
        card.addView(option(AdvancedOptions.SCHEDULE, "schedule", "0"));
        divider(card);
        card.addView(toggle("avoidCutout", disabledByDefault("avoidCutout"),
                "游戏内避让挖孔摄像头 (avoidCutout)",
                "画面仍铺满全屏，开启后仅将与挖孔重叠的窗口/资源栏/时间栏自动挪开"
                        + (compat ? "（当前已开启兼容模式，此项暂不生效）" : "")));
        divider(card);
        card.addView(toggle("winterShadow", enabledByDefault("winterShadow"),
                "冬季雪地阴影绘制 (winterShadow)", "关闭可减轻冬季大雪地图 GPU 渲染负载"));
        divider(card);
        card.addView(toggle("atlasSeams", !"0".equals(read.apply("atlasSeams", "1")),
                "图集接缝防渗色 (atlasSeams)", "消除贴图缩放与拼接边缘的细微杂线（推荐开启）"));
        divider(card);
        String icons = read.apply("plainIcons", "auto").toLowerCase(Locale.US);
        card.addView(ui.segment(AdvancedOptions.PLAIN_ICONS, AdvancedOptions.PLAIN_ICONS.valueOr(icons, "auto"),
                blockedIcons, selectIcons));
        divider(card);
        card.addView(toggle("showCounters", disabledByDefault("showCounters"),
                "显示右下角 TPS 和 FPS (showCounters)",
                "同步游戏内「设置 → 界面 → 显示 TPS 和 FPS」，在右下角实时时钟下方显示真实帧率与每秒 tick（若已装性能类 Mod 可关闭避免重复）"));
        divider(card);
        String perf = read.apply("mobilePerformance", "1");
        card.addView(toggle("mobilePerformance", !"0".equals(perf) && !"false".equalsIgnoreCase(perf),
                "手机触控优化", "复用按键绘制回调，减少空闲视角摇杆计算。游戏内「选项 → 界面」也可切换。"));
        divider(card);
        card.addView(toggle("showMemOverlay", enabledByDefault("showMemOverlay"),
                "显示顶部内存悬浮窗 (showMemOverlay)",
                "顶部居中紧凑半透明浮窗，仅显示实时进程内存 (RSS) 与 GPU 显存占用/上限 (VRAM)，不重复显示 FPS/TPS（开开发者模式自动避让）"));
        divider(card);
        card.addView(toggle("workshopUpdates", enabledByDefault("workshopUpdates"),
                "每日自动检查工坊 Mod 更新 (workshopUpdates)",
                "已登录 Steam 时，启动器每天自动静默检查已装工坊模组并在首页提示更新"));
        divider(card);
        card.addView(toggle("compatMode", compat, "界面布局兼容模式 (compatMode)",
                "界面与电脑版一致（排查 UI 模组错位）；开启后会停用挖孔避让、指令栏重排与独立 HUD 缩放（需重启生效）"));
        return card;
    }

    private int schedulerSetting(String key) {
        try { return Integer.parseInt(read.apply(key, "0").trim()); }
        catch (Throwable ignored) { return 0; }
    }

    LinearLayout cpu(UnaryOperator<View> guard, LauncherUi.SegmentListener preset,
                     Consumer<Boolean> togglePin, Consumer<Boolean> toggleHint) {
        LinearLayout card = ui.section();
        boolean pinOn = schedulerSetting("schedPin") != 0;
        int hintMs = schedulerSetting("schedHintMs");
        String fallback = hintMs == 16 ? "1" : "0";
        boolean hintOn = !"0".equals(read.apply("schedHintAuto", fallback).trim())
                && !"false".equalsIgnoreCase(read.apply("schedHintAuto", fallback).trim());
        String selected = AdvancedOptions.cpuPreset(pinOn, hintOn, hintMs);
        card.addView(guard.apply(ui.segment(AdvancedOptions.CPU_PRESET, selected, preset)));
        divider(card);
        card.addView(guard.apply(option(AdvancedOptions.WORKERS, "schedWorkers", "sys")));
        divider(card);
        card.addView(guard.apply(option(AdvancedOptions.RENDER, "schedRender", "sys")));
        divider(card);
        card.addView(guard.apply(LauncherUi.settingRow(context, pal, "主线程绑定超大核 (schedPin)",
                "锁定单核最高主频跑主循环（发热更高）",
                LauncherUi.appleSwitch(context, pal, pinOn, () -> togglePin.accept(pinOn)))));
        divider(card);
        card.addView(guard.apply(LauncherUi.settingRow(context, pal, "ADPF 性能提示会话 (schedHintAuto)",
                "向系统汇报每帧负载以稳住频率",
                LauncherUi.appleSwitch(context, pal, hintOn, () -> toggleHint.accept(hintOn)))));
        divider(card);
        card.addView(option(AdvancedOptions.BATCHES, "jobBatches", "8"));
        return card;
    }

    View chipHeader(String tag, String recommended, boolean guardOn) {
        LinearLayout header = LauncherUi.row(context);
        int side = LauncherUi.dp(context, 14);
        header.setPadding(side, LauncherUi.dp(context, 10), side, LauncherUi.dp(context, 8));
        String title = "本机：" + tag + " · 推荐" + recommended
                + (guardOn ? " · 防误触已开" : " · 已临时解锁");
        header.addView(LauncherUi.text(context, title, 12f, guardOn ? pal.accent : pal.orange, true));
        return header;
    }

    View guardSwitch(String mode, boolean on, Runnable requestChange) {
        return LauncherUi.settingRow(context, pal, mode + "防误触保护",
                on ? "已锁定高危与跨芯片项（推荐开启）" : "已临时解锁，点此恢复锁定并校准",
                LauncherUi.appleSwitch(context, pal, on, requestChange));
    }

    interface Guard {
        View wrap(View row, boolean locked, boolean snapdragon, String reason);
    }

    private View memoryChoice(EngineMemoryLimits limits, Choice choice, String fallback,
                              BiConsumer<Choice, String> select) {
        String raw = read.apply(choice.key, fallback);
        if (choice == Choice.COLD && "5".equals(raw)) raw = "4";
        String current = choice == Choice.QUALITY ? AdvancedOptions.astcQualityValue(raw)
                : choice.options.valueOr(raw, fallback);
        return ui.segment(choice.options, current, limits.blocked(choice), v -> select.accept(choice, v));
    }

    LinearLayout memory(EngineMemoryLimits limits, Guard guard, Supplier<String> budget,
                        Supplier<String> audit, BiConsumer<Choice, String> select) {
        LinearLayout card = ui.section();
        boolean qcom = limits.snapdragon;
        String nativeTextures = "骁龙原生 BC7，无需 ASTC";
        card.addView(guard.wrap(astcSwitch(), limits.guarded(), qcom,
                qcom ? nativeTextures : "Mali 关 ASTC 显存暴涨 4 倍"));
        divider(card);
        card.addView(guard.wrap(memoryChoice(limits, Choice.QUALITY, "10", select), qcom, true, nativeTextures));
        divider(card);
        String threads = Runtime.getRuntime().availableProcessors() >= 8 ? "2" : "1";
        card.addView(guard.wrap(memoryChoice(limits, Choice.THREADS, threads, select), qcom, true, nativeTextures));
        divider(card);
        card.addView(guard.wrap(memoryChoice(limits, Choice.CACHE, "auto", select), qcom, true, nativeTextures));
        divider(card);
        card.addView(guard.wrap(trimSwitch(), limits.guarded(), qcom, "保持读档裁剪防杀后台"));
        divider(card);
        card.addView(memoryChoice(limits, Choice.SWAP, "512", select));
        divider(card);
        card.addView(memoryChoice(limits, Choice.COLD, "10", select));
        divider(card);
        card.addView(memoryChoice(limits, Choice.POOL, "32", select));
        divider(card);

        String current = AdvancedOptions.VRAM.valueOr(budget.get(), "auto");
        card.addView(ui.segment(AdvancedOptions.VRAM, current, limits.blocked(Choice.VRAM), value -> {
            if (!value.equals(current)) select.accept(Choice.VRAM, value);
        }));
        addVramWarning(card, current, audit.get());
        return card;
    }

    private View astcSwitch() {
        return toggle("astc", !"0".equals(read.apply("astc", "1")),
                "ASTC 硬件压缩 (astc)", "仅天玑/Mali 生效，骁龙原生用 BC7");
    }

    private View trimSwitch() {
        return toggle("trimAfterLoad", !"0".equals(read.apply("trimAfterLoad", "1")),
                "读档后内存裁剪 (trimAfterLoad)", "进图后整理大对象堆并归还空闲页");
    }

    private void addVramWarning(LinearLayout memCard, String curVram, String lastVramAudit) {
        boolean vramRisky = AdvancedOptions.isRelaxedBudget(curVram);
        LinearLayout vramWarnBox = new LinearLayout(context);
        vramWarnBox.setOrientation(LinearLayout.VERTICAL);
        vramWarnBox.setBackground(LauncherUi.roundRect(context,
            vramRisky ? pal.redTint : pal.orangeTint,
            vramRisky ? pal.red : 0, 10f));
        vramWarnBox.setPadding(LauncherUi.dp(context, 12), LauncherUi.dp(context, 8), LauncherUi.dp(context, 12), LauncherUi.dp(context, 8));
        String vramWarnTitle = AdvancedOptions.vramWarningTitle(curVram);
        vramWarnBox.addView(LauncherUi.text(context, vramWarnTitle, 11.5f, vramRisky ? pal.red : pal.orange, true));
        TextView vramWarnBody = LauncherUi.text(context,
            "• 强杀闪退：安卓共用物理内存，图形内存超过 ~6 GB 易触发系统内存泄漏看门狗无征兆杀进程（存档丢失）；\n"
            + "• 卡顿与发热：推迟冷贴图卸载会显著推高 zRAM 换出与发热；12 GB 及以下设备切勿放宽，日常强烈建议保持「自动≤4G」。",
            11f, pal.secondary, false);
        vramWarnBody.setPadding(0, LauncherUi.dp(context, 3), 0, 0);
        vramWarnBox.addView(vramWarnBody);
        if (!lastVramAudit.isEmpty())
        {
            TextView tvAuditVram = LauncherUi.text(context, "上次游戏实测：" + lastVramAudit, 10.5f, pal.tertiary, false);
            tvAuditVram.setPadding(0, LauncherUi.dp(context, 4), 0, 0);
            vramWarnBox.addView(tvAuditVram);
        }
        LinearLayout.LayoutParams vwLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        vwLp.leftMargin = LauncherUi.dp(context, 12);
        vwLp.rightMargin = LauncherUi.dp(context, 12);
        vwLp.bottomMargin = LauncherUi.dp(context, 10);
        memCard.addView(vramWarnBox, vwLp);
    }
}
