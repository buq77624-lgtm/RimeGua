package com.local.waylith.port;

import android.content.Context;
import android.view.View;
import android.widget.LinearLayout;

import com.local.waylith.port.GuideSpotlightOverlay.StepSpec;

/** Each page declares its destination alongside its copy. The host controls navigation. */
final class GuideContent {
    final StepSpec[] steps;
    final int[] tabs;

    private static final class Page {
        final int tab;
        final StepSpec step;

        Page(int tab, String kicker, String title, String body, String marker, String[] badges, boolean swipe) {
            this.tab = tab;
            step = new StepSpec(kicker, title, body, marker, badges, swipe);
        }
    }

    private GuideContent(Page... pages) {
        steps = new StepSpec[pages.length];
        tabs = new int[pages.length];
        for (int i = 0; i < pages.length; i++) {
            steps[i] = pages[i].step;
            tabs[i] = pages[i].tab;
        }
    }

    static GuideContent create(int home, int versions, int mods, int workshop, int ai) {
        return new GuideContent(
            new Page(home,
                "01 // CHIP MODE",
                "芯片模式（骁龙 / 天玑）",
                "按芯片自动匹配兼容配置并防误触，点下方可随时切换。",
                "① 骁龙 / 天玑模式",
                null,
                false
            ),
            new Page(home,
                "02 // LAUNCH & PERFORMANCE",
                "主控制台与性能档位",
                "从启动卡进入游戏。下方可切换性能档位，点芯片名称查看保护选项。",
                "② 启动与性能档位",
                new String[] { "立即启动", "极速 / 均衡 / 省内存" },
                false
            ),
            new Page(home,
                "03 // DOCK & SWIPE GESTURE",
                "底栏导航与左右滑切页",
                "左右滑动切页。点首页的「编辑首页」可调整模块位置、宽度和显示内容。",
                "③ 底栏导航 & 左右滑动",
                new String[] { "← 左滑 / 右滑 →", "长按拖动" },
                true
            ),
            new Page(versions,
                "04 // VERSIONS & SAVES",
                "导入本体与存档管理",
                "点「导入新版本」选择 RimWorld 1.7 压缩包或文件夹，支持多版本与存档备份。",
                "④ 本体与版本切换",
                new String[] { "ZIP / 文件夹", "存档备份" },
                false
            ),
            new Page(mods,
                "05 // RIMARCHO & RML",
                "智能排序与 RML",
                "点「智能排序」自动分析依赖并标出建议位次，支持快照与 .rml 导入导出。",
                "⑤ 智能排序与快照",
                new String[] { "智能排序", ".rml 方案", "离线预编译" },
                false
            ),
            new Page(workshop,
                "06 // WORKSHOP & BOOST",
                "创意工坊与连接加速",
                "游客可搜索和下载公开模组。查看订阅或同步云存档时，在「账号」选择「连接个人账号」，再点「App 验证」。",
                "⑥ 独立工坊服务",
                new String[] { "App 验证", "扫码登录", "网络加速" },
                false
            ),
            new Page(ai,
                "07 // AI TRANSLATE & LOGFIX",
                "AI 汉化与红字排错",
                "点「后台全部汉化」可边玩边译；切换「红字排错」一键定位报错模组。",
                "⑦ AI 汉化 / 红字排错",
                new String[] { "边玩边译", "红字定位" },
                false
            ),
            new Page(home,
                "08 // BACKGROUND TASKS",
                "顶部快捷栏与后台任务",
                "预编译、工坊与汉化会在顶部显示进度，随时可点「使用引导」重看或切模式。",
                "⑧ 顶部快捷栏",
                new String[] { "后台进度", "随时重看" },
                false
            )
        );
    }

    static View chipWidget(Context context, LauncherUi.Palette pal, String mode, String chip,
                           String recommended, LauncherUi.SegmentListener select) {
        LinearLayout box = new LinearLayout(context);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(LauncherUi.roundRect(context, pal.inputBg, pal.separator, 12f));
        int pad = LauncherUi.dp(context, 10f);
        box.setPadding(pad, pad, pad, pad);
        box.addView(LauncherUi.text(context, "本机：" + chip + "（推荐" + recommended + "）",
                11.5f, pal.label, true));
        box.addView(LauncherUi.vGap(context, 8));
        boolean dimensity = LauncherBackend.CHIP_MODE_DIMENSITY.equals(mode);
        AdvancedOptions choices = AdvancedOptions.chip(dimensity);
        box.addView(LauncherUi.segmentedControl(context, pal, choices.labels(), choices.values(),
                mode, true, select));
        box.addView(LauncherUi.vGap(context, 6));
        String hint = dimensity ? "天玑模式：ASTC 4×4、命令全屏障、禁 W^X，锁定防崩项"
                : "骁龙模式：原生 BC7、保留管线缓存，锁定 Mali 专属项";
        box.addView(LauncherUi.text(context, hint, 11f, pal.secondary, false));
        return box;
    }
}
