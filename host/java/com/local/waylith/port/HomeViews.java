package com.local.waylith.port;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Builds the poster and dashboard for a single home render. Navigation belongs to the activity. */
final class HomeViews {
    private final Context context;
    private final LauncherUi.Palette pal;
    private final LauncherBackend.DashboardStats stats;
    private final float widthDp;
    private final float fontScale;
    TextView aiCount;
    TextView aiHint;

    HomeViews(Context context, LauncherUi.Palette pal, LauncherBackend.DashboardStats stats,
              float widthDp, float fontScale) {
        this.context = context;
        this.pal = pal;
        this.stats = stats;
        this.widthDp = widthDp;
        this.fontScale = fontScale;
    }

    private static final String[] CARDS = { "启用模组", "游戏存档", "可用内存", "智能汉化", "创意工坊", "数据目录" };

    static String shortVersion(String v)
    {
        if (v == null || v.trim().isEmpty()) return "未导入";
        int sp = v.indexOf(' ');
        return sp > 0 ? v.substring(0, sp) : v;
    }

    static String profileNote(String curPerf, String homeGc, String homeGen0Raw, String homeHeap, String homeCold) {
        String homeGen0 = "0x1800000".equalsIgnoreCase(homeGen0Raw) ? "24M"
            : ("0x2000000".equalsIgnoreCase(homeGen0Raw) ? "32M"
            : ("0x4000000".equalsIgnoreCase(homeGen0Raw) ? "64M" : homeGen0Raw));
        String coldDesc = "0".equals(homeCold) ? "关" : (homeCold + "分");
        String prefix = "lowmem".equals(curPerf) ? "省内存防杀："
            : "fast".equals(curPerf) ? "极速开局：关 PGO · " : "均衡（推荐）：开 PGO · ";
        String heapLabel = "lowmem".equals(curPerf) ? "堆顶" : "堆";
        return prefix + "GC" + homeGc + " · Gen0 " + homeGen0 + " · " + heapLabel + homeHeap + " · 冷贴图" + coldDesc;
    }

    TextView singleLine(String value, float size, int color, boolean bold) {
        TextView t = LauncherUi.text(context, value, size, color, bold);
        t.setSingleLine(true);
        t.setHorizontallyScrolling(false);
        t.setEllipsize(TextUtils.TruncateAt.END);
        return t;
    }

    LinearLayout profileHeader(String label, View.OnClickListener advanced,
                               View.OnClickListener bootLog, View.OnClickListener guideAction) {
        LinearLayout card = LauncherUi.glassCard(context, pal, 14, 12);
        LinearLayout header = LauncherUi.row(context);
        TextView mode = singleLine(label + "  ›", 14, pal.accent, true);
        mode.setOnClickListener(advanced);
        header.addView(mode, new LinearLayout.LayoutParams(0, -2, 1));
        if (!TextUtils.isEmpty(stats.lastBootSeconds)) {
            TextView tag = LauncherUi.goldTag(context, pal, "上次 " + stats.lastBootSeconds);
            tag.setOnClickListener(bootLog);
            header.addView(tag);
            header.addView(LauncherUi.hGap(context, 6));
        }
        TextView guide = LauncherUi.tag(context, "引导", pal.inputBg, pal.secondary);
        guide.setOnClickListener(guideAction);
        header.addView(guide);
        card.addView(header);
        card.addView(LauncherUi.vGap(context, 9));
        return card;
    }

    void addPresets(LinearLayout card, String current, boolean restrict, LauncherUi.SegmentListener select) {
        View choices = LauncherUi.segmentedControl(context, pal,
                new String[]{"极速", "均衡", "省内存"}, new String[]{"fast", "balanced", "lowmem"},
                current, true, new boolean[]{restrict, restrict, false}, select);
        card.addView(choices, new LinearLayout.LayoutParams(-1, -2));
    }

    void addProfileInfo(LinearLayout card, String note, String shortChip, boolean guard, View.OnClickListener open) {
        TextView hint = LauncherUi.text(context, note, 11f, pal.secondary, false);
        hint.setPadding(LauncherUi.dp(context, 2), LauncherUi.dp(context, 6), LauncherUi.dp(context, 2), 0);
        hint.setMaxLines(2);
        hint.setEllipsize(TextUtils.TruncateAt.END);
        hint.setClickable(true);
        hint.setOnClickListener(open);
        card.addView(hint);
        TextView chip = singleLine(shortChip + (guard ? " · 保护已开启" : " · 已临时解锁") + "  ›",
                12, guard ? pal.secondary : pal.orange, true);
        chip.setPadding(0, LauncherUi.dp(context, 7), 0, 0);
        chip.setOnClickListener(open);
        card.addView(chip);
    }

    void addTile(MovableGrid dashboard, int icon, String value, String hint, int tint, View.OnClickListener action) {
        String name = CARDS[dashboard.getChildCount()];
        boolean narrow = widthDp < 365;
        int pad = LauncherUi.dp(context, narrow ? 11 : 14);
        LinearLayout card = LauncherUi.glassCard(context, pal, 0, 0);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(pad, LauncherUi.dp(context, 12), pad, LauncherUi.dp(context, 12));
        TextView title = singleLine(name, 12.5f, pal.secondary, true);
        Drawable gauge = null;
        if (!narrow && fontScale <= 1.15f && (icon == PanelIcon.MEMORY || icon == PanelIcon.FILES)) {
            long free = icon == PanelIcon.MEMORY ? stats.availRamMb : stats.freeStorageMb;
            long total = icon == PanelIcon.MEMORY ? stats.totalRamMb : stats.totalStorageMb;
            if (total > 0) gauge = PanelIcon.gauge(pal.separator, tint, LauncherUi.dp(context, 18), (float) free / total);
        }
        title.setCompoundDrawables(new PanelIcon(icon, tint, LauncherUi.dp(context, 17)), null, gauge, null);
        title.setCompoundDrawablePadding(LauncherUi.dp(context, 7));
        card.addView(title);
        card.addView(LauncherUi.vGap(context, 7));
        TextView metric = singleLine(value, 21, pal.label, true);
        metric.setAutoSizeTextTypeUniformWithConfiguration(13, 22, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
        metric.setGravity(Gravity.CENTER_VERTICAL);
        card.addView(metric, new LinearLayout.LayoutParams(-1, LauncherUi.dp(context, 29)));
        card.addView(LauncherUi.vGap(context, 3));
        TextView detail = singleLine(hint, 11.5f, pal.secondary, false);
        card.addView(detail);
        if (icon == PanelIcon.AI) {
            aiCount = metric;
            aiHint = detail;
        }
        card.setContentDescription(name + "，" + value + "，" + hint + "，长按拖动排序");
        card.setOnClickListener(action);
        LauncherUi.attachPressMotion(card);
        dashboard.addTile(card);
    }

    LinearLayout poster(LaunchPanorama panorama, boolean phone, boolean phoneLand,
                        View.OnClickListener versions, View.OnClickListener mods,
                        View.OnClickListener launch, View.OnClickListener stop) {
        LauncherBackend.GameVersionInfo activeVer = stats.activeVersion;
        LinearLayout poster = new LinearLayout(context);
        poster.setOrientation(LinearLayout.VERTICAL);
        poster.setBackground(panorama);
        poster.setClipToOutline(true);
        int inset = LauncherUi.dp(context, phone ? 18 : 22);
        poster.setPadding(inset, inset, inset, inset);
        poster.setMinimumHeight(LauncherUi.dp(context, phoneLand ? 175 : 196));
        String state = stats.gameProcessRunning ? "游戏运行中" : stats.gameReady ? "准备就绪" : "首次设置";
        LinearLayout status = LauncherUi.row(context);
        View dot = new View(context);
        dot.setBackground(LauncherUi.roundRect(context, stats.gameProcessRunning ? pal.green : pal.accent, 0, 99));
        int size = LauncherUi.dp(context, 7);
        status.addView(dot, new LinearLayout.LayoutParams(size, size));
        status.addView(LauncherUi.hGap(context, 7));
        status.addView(singleLine(state, 12, pal.accent, true));
        poster.addView(status);
        poster.addView(LauncherUi.vGap(context, 9));
        TextView version = singleLine(stats.gameReady ? "RimWorld " + shortVersion(stats.gameVersion) : "导入 RimWorld", 25, pal.label, true);
        version.setAutoSizeTextTypeUniformWithConfiguration(14, 27, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
        version.setGravity(Gravity.CENTER_VERTICAL);
        version.setOnClickListener(versions);
        version.setContentDescription(version.getText() + "，管理游戏版本");
        version.setLetterSpacing(-.022f);
        int reserved = LauncherUi.dp(context, widthDp < 355 ? 68 : phone ? 92 : 100);
        LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(-1, LauncherUi.dp(context, 36));
        vlp.rightMargin = reserved;
        poster.addView(version, vlp);
        String pack = activeVer != null && !TextUtils.isEmpty(activeVer.boundModpack) ? activeVer.boundModpack : "当前排序";
        String dlcs = activeVer == null ? "" : activeVer.dlcs;
        String summary = TextUtils.isEmpty(dlcs) || "无".equals(dlcs) ? "" :
            "  ·  " + dlcs.split(" · ").length + " 个 DLC";
        TextView meta = singleLine(stats.gameReady ? pack + summary : "选择正版 PC 游戏目录或 ZIP", 12.5f, pal.secondary, false);
        meta.setOnClickListener(mods);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(-1, -2);
        mlp.rightMargin = reserved + LauncherUi.dp(context, 10);
        poster.addView(meta, mlp);
        poster.addView(LauncherUi.vGap(context, 18));
        poster.addView(LauncherUi.flexSpacer(context));
        LinearLayout actions = LauncherUi.row(context);
        TextView play = LauncherUi.goldButton(context, pal,
            stats.gameProcessRunning ? "回到游戏" : stats.gameReady ? "立即启动" : "选择本体",
            launch);
        play.setTextSize(15);
        play.setSingleLine(true);
        play.setCompoundDrawables(new PanelIcon(PanelIcon.PLAY, pal.goldInk, LauncherUi.dp(context, 16)), null, null, null);
        play.setCompoundDrawablePadding(LauncherUi.dp(context, 7));
        play.setGravity(Gravity.CENTER);
        play.setMinimumHeight(LauncherUi.dp(context, 46));
        play.setPadding(inset,0,inset,0);
        actions.addView(play);
        if (stats.gameProcessRunning) {
            actions.addView(LauncherUi.hGap(context, 10));
            actions.addView(LauncherUi.destructiveButton(context, pal, "结束进程", stop));
        }
        poster.addView(actions);
        return poster;
    }
}
