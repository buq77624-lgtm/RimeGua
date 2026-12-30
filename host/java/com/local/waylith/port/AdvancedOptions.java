package com.local.waylith.port;

/** Display choices only. Device restrictions and setting writes stay with the caller. */
final class AdvancedOptions {
    final String title;
    final String subtitle;
    private final String[] labels;
    private final String[] values;

    private AdvancedOptions(String title, String subtitle, String[] labels, String[] values) {
        if (labels.length != values.length) throw new IllegalArgumentException(title);
        this.title = title;
        this.subtitle = subtitle;
        this.labels = labels;
        this.values = values;
    }

    // A control may keep the arrays after the dialog is rebuilt.
    String[] labels() { return labels.clone(); }
    String[] values() { return values.clone(); }

    String valueOr(String raw, String fallback) {
        for (String value : values) if (value.equals(raw)) return raw;
        return fallback;
    }

    static AdvancedOptions gcConserve(boolean guardLocked, boolean qcomLowRam8g) {
        return new AdvancedOptions(
            "GC 内存保守级别 (GCConserveMemory)",
            guardLocked ? "16G 以下限 ≥5，10G 以下限 ≥7" : (qcomLowRam8g ? "8G 以下限 ≥7 防杀后台" : "0 更流畅，7~9 更省内存"),
            new String[] { "0 流畅", "5 均衡", "7 省存", "9 极限" },
            new String[] { "0", "5", "7", "9" });
    }

    static AdvancedOptions gen0(boolean guardLocked, boolean qcomLowRam8g) {
        return new AdvancedOptions(
            "Gen0 新生代缓冲区 (GCgen0size)",
            guardLocked ? "12G 以下限 ≤32M 防 OOM" : (qcomLowRam8g ? "8G 以下限 ≤32M 防 OOM" : "高配推荐 64M，中低配 24M~32M"),
            new String[] { "24M", "32M", "64M" },
            new String[] { "0x1800000", "0x2000000", "0x4000000" });
    }

    static AdvancedOptions heap(String autoHeapLbl) {
        return new AdvancedOptions(
            "托管堆硬上限 (GCHeapHardLimit)",
            "防止模组托管堆无限膨胀触发 OOM / 杀后台（本机推荐 " + autoHeapLbl + "）",
            new String[] { "自动", "2.25G", "2.5G", "3.25G", "4G" },
            new String[] { "auto", "0x90000000", "0xa0000000", "0xd0000000", "0x100000000" });
    }

    static final AdvancedOptions FRAME_RATE = new AdvancedOptions(
        "游戏帧率上限 (frameRate)",
        "手机端推荐 60 帧以控制温控降频，高刷平板与旗舰可选 90~165",
        new String[] { "30", "60", "90", "120", "144", "165" },
        new String[] { "30", "60", "90", "120", "144", "165" });

    static final AdvancedOptions SCHEDULE = new AdvancedOptions(
        "算力分配策略 (schedule)",
        "高压战斗时优先保画面帧率还是保三倍速逻辑推进",
        new String[] { "默认", "稳帧", "稳倍速" },
        new String[] { "0", "1", "2" });

    static final AdvancedOptions PLAIN_ICONS = new AdvancedOptions(
        "列表简化图标 (plainIcons)",
        "天玑/Mali 自动开启防灰块，骁龙保持自动保留材质",
        new String[] { "自动", "关闭", "开启" },
        new String[] { "auto", "0", "1" });

    static AdvancedOptions chip(boolean isDimMode) {
        return new AdvancedOptions(
            "切换芯片模式",
            isDimMode ? "天玑：ASTC、全屏障、禁 W^X、防崩护栏" : "骁龙：原生 BC7、保留管线缓存、防误触",
            new String[] { "骁龙模式", "天玑模式" },
            new String[] { LauncherBackend.CHIP_MODE_SNAPDRAGON, LauncherBackend.CHIP_MODE_DIMENSITY });
    }

    static final AdvancedOptions PIPELINE_CACHE = new AdvancedOptions(
        "Vulkan 管线缓存 (pipelinecache)",
        "天玑关闭防并发崩，骁龙开启加速热启动",
        new String[] { "自动", "强制关", "强制开" },
        new String[] { "auto", "0", "1" });

    static final AdvancedOptions BARRIERS = new AdvancedOptions(
        "Vulkan 命令全屏障 (barriers)",
        "天玑开启防图标花屏，骁龙禁用防掉帧",
        new String[] { "自动", "强制开", "强制关" },
        new String[] { "auto", "1", "0" });

    static final AdvancedOptions DEPTH = new AdvancedOptions(
        "深度缓冲 D24 降级 (depth24)",
        "老 Mali 降 D24 防闪退，骁龙保持原生 D32",
        new String[] { "自动", "强制 D24", "强制 D32" },
        new String[] { "auto", "1", "0" });

    static final AdvancedOptions ASTC_QUALITY = new AdvancedOptions(
        "ASTC 编码画质 (astcQuality)",
        "仅天玑/Mali 生效，默认 10（老 Mali 选 0）",
        new String[] { "极速 0", "标准 10", "高清 60", "精细 98" },
        new String[] { "0", "10", "60", "98" });

    static String astcQualityValue(String raw) {
        return ASTC_QUALITY.valueOr(raw, "85".equals(raw) ? "98" : "10");
    }

    static final AdvancedOptions ASTC_THREADS = new AdvancedOptions(
        "ASTC 并发线程 (astcThreads)",
        "仅天玑/Mali 生效，推荐 ≤2 核",
        new String[] { "1 核", "2 核", "4 核" },
        new String[] { "1", "2", "4" });

    static final AdvancedOptions ASTC_CACHE = new AdvancedOptions(
        "ASTC 磁盘缓存上限 (astcCacheMB)",
        "仅天玑/Mali 生效，自动按可用空间分配 3G~8G",
        new String[] { "自动", "2G", "4G", "6G" },
        new String[] { "auto", "2048", "4096", "6144" });

    static final AdvancedOptions TRIM_SWAP = new AdvancedOptions(
        "裁剪 Swap 阈值 (trimSwapLimit)",
        "超阈值跳过全堆遍历防假死（8G 限 256M，其余 512M）",
        new String[] { "256M", "512M", "1024M" },
        new String[] { "256", "512", "1024" });

    static final AdvancedOptions COLD_TEXTURE = new AdvancedOptions(
        "冷贴图自动卸载 (coldTextureMinutes)",
        "定时卸载闲置贴图省显存（默认 10 分，8G 限 4 分）",
        new String[] { "关闭", "4分", "10分", "20分" },
        new String[] { "0", "4", "10", "20" });

    static final AdvancedOptions TEMPORARIES = new AdvancedOptions(
        "临时贴图复用池 (keepTemporaries)",
        "限制单帧临时 RenderTexture 数量防爆 Swap",
        new String[] { "16", "32", "64" },
        new String[] { "16", "32", "64" });

    static boolean isRelaxedBudget(String curVram) {
        return "6144".equals(curVram) || "8192".equals(curVram) || "0".equals(curVram);
    }

    static String vramWarningTitle(String curVram) {
        return isRelaxedBudget(curVram)
            ? ("⚠ 当前已放宽显存上限（" + ("0".equals(curVram) ? "不限" : (Integer.parseInt(curVram) / 1024) + " GB") + " · 高风险）")
            : "⚠ 放宽或解除 4096 MB 上限的危害说明";
    }

    static final AdvancedOptions VRAM = new AdvancedOptions(
        "引擎显存上限 (vram.txt)",
        "默认自动封顶 4G，16G+ 骁龙可按需调至 6G/8G（重启生效）",
        new String[] { "自动≤4G", "4G", "6G", "8G", "不限" },
        new String[] { "auto", "4096", "6144", "8192", "0" });

    // Older configs may only record a positive ADPF hint interval.
    static String cpuPreset(boolean pinned, boolean automaticHint, int hintMs) {
        if (!pinned) return "0";
        return automaticHint || hintMs > 0 ? "2" : "1";
    }

    static final AdvancedOptions CPU_PRESET = new AdvancedOptions(
        "CPU 调度策略（同步游戏内画面页）",
        "默认由系统均衡调度；大核+ADPF 更易撞温控降频",
        new String[] { "默认 (系统)", "大核专享", "大核+ADPF" },
        new String[] { "0", "1", "2" });

    static final AdvancedOptions WORKERS = new AdvancedOptions(
        "工作线程核心亲和 (schedWorkers)",
        "控制并行 JobWorker 是否避开小核",
        new String[] { "系统", "禁小核", "仅大核" },
        new String[] { "sys", "nosmall", "big" });

    static final AdvancedOptions RENDER = new AdvancedOptions(
        "渲染线程核心亲和 (schedRender)",
        "指定渲染线程运行的 CPU 核心范围",
        new String[] { "系统", "禁小核", "仅大核" },
        new String[] { "sys", "nosmall", "big" });

    static final AdvancedOptions BATCHES = new AdvancedOptions(
        "并行任务切片粒度 (jobBatches)",
        "大核小核混合架构下细分工作片可减少木桶效应等待",
        new String[] { "关闭(0)", "4", "8(默认)", "12" },
        new String[] { "0", "4", "8", "12" });

    static final AdvancedOptions INPUT_MODE = new AdvancedOptions(
        "交互模式 (inputMode)",
        "外接蓝牙键鼠/手柄或纯手指触摸游玩切换",
        new String[] { "自动", "纯触控", "键鼠" },
        new String[] { "auto", "touch", "mouse" });

    static AdvancedOptions gizmoScale(boolean compatOn) {
        return new AdvancedOptions(
            "底部指令按钮缩放 (gizmoScale)",
            "手机窄屏推荐 85% 或 70% 以免命令栏遮挡地图"
                + (compatOn ? "（当前已开启兼容模式，此项暂不生效）" : ""),
            new String[] { "70%", "85%", "100%" },
            new String[] { "70", "85", "100" });
    }

    static AdvancedOptions gizmoRows(boolean compatOn) {
        return new AdvancedOptions(
            "指令栏最大行数 (gizmoRows)",
            "命令图标超过设定行数时自动缩小（最小 60%）；不限(关) 则按常规多行排布"
                + (compatOn ? "（当前已开启兼容模式，此项暂不生效）" : ""),
            new String[] { "1 行", "2 行", "3 行", "不限(关)" },
            new String[] { "1", "2", "3", "0" });
    }

    static final AdvancedOptions KEY_WHEEL = new AdvancedOptions(
        "虚拟按键模式 (keyWheelMode)",
        "一级直出平铺所有按键（通过 ⚙ 实时拖动）；二级圆盘为传统按键盘",
        new String[] { "一级直出", "二级圆盘" },
        new String[] { "flat", "wheel" });
}
