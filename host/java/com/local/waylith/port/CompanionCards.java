package com.local.waylith.port;

import android.content.Context;
import android.graphics.Bitmap;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** One per launcher. Only the message positions survive rebuilding a card. */
final class CompanionCards {
    private int geminiPokeIdx = 0;

    private int baPokeIdx = 0;

    private static final String[] BA_POKE_LINES_ARONA = {
        "老师，什亭之匣已就绪——今天打算开启哪个殖民地存档呢？",
        "晴空高对比界面已加载，模组与排序状态都在掌控之中哦～",
        "点按右侧可切换普拉娜暗色主题。",
        "零报错开局是最棒的汇报！需要重排模组或下载工坊内容随时吩咐～"
    };

    private static final String[] BA_POKE_LINES_PLANA = {
        "老师，夜间低噪护眼配色已启用，系统调度与内存监测待命中。",
        "已同步核心补丁与后台回收策略，大型存档请安心继续调试。",
        "什亭之匣静默监视中。需要高亮度日间界面时，可随时切回阿罗娜。",
        "当前核心运行参数稳定，未检测到异常阻断信号。"
    };

    private static final String[] GEMINI_POKE_LINES = {
        "再戳就把你流放到冰原地图喵！……开玩笑的，快回来嘛。",
        "别闹，我在给 147 个模组排序呢，排错了你负责哦？",
        "哼，热重载一下就好了，才、才不是被你戳得脸红！",
        "JIT 预热中……你的手指怎么比 CPU 还烫喵！",
        "「Mental break」我翻成「心态崩了喵」，信达雅吧？夸我！",
        "殖民者饿了要吃饭，我饿了要吃棒棒糖——快投喂！",
        "尾巴不许摸！……好吧，就一下，摸完乖乖去开局。",
        "今天零红字报错，奖励你一颗金色星星 ⭐"
    };

    View gemini(Context context, LauncherUi.Palette pal, boolean compact, Bitmap geminiAvatarBmp)
    {
        LinearLayout card = LauncherUi.glassCard(context, pal, compact ? 13f : 16f, compact ? 11f : 12f);
        card.setClickable(true);
        card.setFocusable(true);
        LauncherUi.attachPressMotion(card);

        LinearLayout row = LauncherUi.row(context);
        final FrameLayout avRing = new FrameLayout(context);
        avRing.setBackground(LauncherUi.roundRect(context, pal.accentTint, pal.accent, 14f));
        int ringPad = LauncherUi.dp(context, 2);
        avRing.setPadding(ringPad, ringPad, ringPad, ringPad);

        FrameLayout avClip = new FrameLayout(context);
        avClip.setBackground(LauncherUi.roundRect(context, pal.inputBg, 0, 12f));
        avClip.setClipToOutline(true);
        int avSz = LauncherUi.dp(context, compact ? 48 : 54);
        if (geminiAvatarBmp != null && !geminiAvatarBmp.isRecycled())
        {
            ImageView iv = new ImageView(context);
            iv.setImageBitmap(geminiAvatarBmp);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            avClip.addView(iv, new FrameLayout.LayoutParams(avSz, avSz));
        }
        else
        {
            TextView tv = LauncherUi.text(context, "✦", 18f, pal.accent, true);
            tv.setGravity(Gravity.CENTER);
            avClip.addView(tv, new FrameLayout.LayoutParams(avSz, avSz));
        }
        avRing.addView(avClip, new FrameLayout.LayoutParams(avSz, avSz));
        row.addView(avRing);
        row.addView(LauncherUi.hGap(context, 12));

        LinearLayout rightCol = new LinearLayout(context);
        rightCol.setOrientation(LinearLayout.VERTICAL);

        LinearLayout meta = LauncherUi.row(context);
        meta.addView(LauncherUi.text(context, "双子星 · Gemini", compact ? 13f : 14f, pal.label, true));
        meta.addView(LauncherUi.hGap(context, 6));
        meta.addView(LauncherUi.tag(context, "在线 · 舔棒棒糖中", pal.greenTint, pal.green));
        if (!compact)
        {
            meta.addView(LauncherUi.hGap(context, 6));
            meta.addView(LauncherUi.tag(context, "点我互动", pal.accentTint, pal.accent));
        }
        rightCol.addView(meta);
        rightCol.addView(LauncherUi.vGap(context, 5));

        final TextView speechTv = LauncherUi.text(context, GEMINI_POKE_LINES[geminiPokeIdx % GEMINI_POKE_LINES.length], compact ? 12f : 12.5f, pal.label, false);
        speechTv.setBackground(LauncherUi.roundRect(context, pal.inputBg, pal.separator, 10f));
        speechTv.setPadding(LauncherUi.dp(context, 10), LauncherUi.dp(context, 7), LauncherUi.dp(context, 10), LauncherUi.dp(context, 7));
        rightCol.addView(speechTv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        row.addView(rightCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(row);

        card.setOnClickListener(new View.OnClickListener()
        {
            @Override public void onClick(View v)
            {
                geminiPokeIdx = (geminiPokeIdx + 1) % GEMINI_POKE_LINES.length;
                speechTv.setText(GEMINI_POKE_LINES[geminiPokeIdx]);
                LauncherUi.popBadge(avRing);
                LauncherUi.popBadge(speechTv);
            }
        });
        return card;
    }

    private static View makeBaAvatarBox(Context context, LauncherUi.Palette pal, Bitmap bmp,
                                        int szPx, int fillCol, int borderCol)
    {
        FrameLayout box = new FrameLayout(context);
        box.setBackground(LauncherUi.roundRect(context, fillCol, borderCol, 10f));
        box.setClipToOutline(true);
        if (bmp != null && !bmp.isRecycled())
        {
            ImageView iv = new ImageView(context);
            iv.setImageBitmap(bmp);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            int pad = LauncherUi.dp(context, 2);
            iv.setPadding(pad, pad, pad, 0);
            box.addView(iv, new FrameLayout.LayoutParams(szPx, szPx));
        }
        else
        {
            View fallback = new View(context);
            fallback.setBackground(new LauncherUi.BaHaloDrawable(pal.dark));
            int inset = LauncherUi.dp(context, 7);
            box.addView(fallback, new FrameLayout.LayoutParams(szPx - inset * 2, szPx - inset * 2, Gravity.CENTER));
        }
        return box;
    }

    View ba(Context context, LauncherUi.Palette pal, boolean compact,
            Bitmap baAronaBmp, Bitmap baPlanaBmp, Runnable onSwitchTheme)
    {
        FrameLayout cardWrap = new FrameLayout(context);
        cardWrap.setBackground(LauncherUi.baPanelHeaderBg(context, pal));
        cardWrap.setClipToOutline(true);
        cardWrap.setElevation(LauncherUi.dp(context, pal.dark ? 2f : 2.5f));
        cardWrap.setClickable(true);
        cardWrap.setFocusable(true);
        LauncherUi.attachPressMotion(cardWrap);

        // Subtle etched character engraving watermark on the right side of the banner (modeled on Image #5)
        android.graphics.Bitmap wmBmp = pal.dark ? baPlanaBmp : baPlanaBmp;
        if (wmBmp != null && !wmBmp.isRecycled())
        {
            ImageView wmIv = new ImageView(context);
            wmIv.setImageBitmap(wmBmp);
            wmIv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            wmIv.setAlpha(pal.dark ? 0.28f : 0.22f);
            int wmW = LauncherUi.dp(context, compact ? 74 : 92);
            int wmH = LauncherUi.dp(context, compact ? 74 : 88);
            FrameLayout.LayoutParams wlp = new FrameLayout.LayoutParams(wmW, wmH, Gravity.END | Gravity.BOTTOM);
            wlp.rightMargin = LauncherUi.dp(context, compact ? 4 : 112);
            cardWrap.addView(wmIv, wlp);
        }

        LinearLayout row = LauncherUi.row(context);
        row.setPadding(
            LauncherUi.dp(context, compact ? 13f : 16f),
            LauncherUi.dp(context, compact ? 12f : 14f),
            LauncherUi.dp(context, compact ? 13f : 16f),
            LauncherUi.dp(context, compact ? 11f : 13f));

        final LinearLayout avatarCluster = LauncherUi.row(context);
        int avSz = LauncherUi.dp(context, compact ? 42 : 48);
        int boxBg = pal.dark ? 0xFF1F2640 : 0xFFEAF4FF;
        int boxRim = pal.dark ? 0xFF47527A : 0xFF9ACDF2;
        if (pal.dark)
        {
            avatarCluster.addView(makeBaAvatarBox(context, pal, baPlanaBmp, avSz, boxBg, boxRim), new LinearLayout.LayoutParams(avSz, avSz));
        }
        else
        {
            int duoSz = LauncherUi.dp(context, compact ? 38 : 44);
            avatarCluster.addView(makeBaAvatarBox(context, pal, baAronaBmp, duoSz, boxBg, boxRim), new LinearLayout.LayoutParams(duoSz, duoSz));
            avatarCluster.addView(LauncherUi.hGap(context, 6));
            avatarCluster.addView(makeBaAvatarBox(context, pal, baPlanaBmp, duoSz, 0xFFF2F6FC, 0xFFC5D5E8), new LinearLayout.LayoutParams(duoSz, duoSz));
        }
        row.addView(avatarCluster);
        row.addView(LauncherUi.hGap(context, 12));

        LinearLayout midCol = new LinearLayout(context);
        midCol.setOrientation(LinearLayout.VERTICAL);

        LinearLayout meta = LauncherUi.row(context);
        String charTitle = pal.dark ? "普拉娜 · P.L.A.N.A" : "阿罗娜 & 普拉娜 · S.C.H.A.L.E";
        meta.addView(LauncherUi.text(context, charTitle, compact ? 13f : 14f, pal.label, true),
            new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        meta.addView(LauncherUi.hGap(context, 6));
        meta.addView(LauncherUi.tag(context, pal.dark ? "暗色模式" : "浅色模式", pal.accentTint, pal.accent));
        if (compact)
        {
            meta.addView(LauncherUi.hGap(context, 5));
            TextView quickMode = LauncherUi.tag(context, pal.dark ? "切阿罗娜 ☀" : "切普拉娜 ☾", pal.gold, pal.goldInk);
            quickMode.setClickable(true);
            quickMode.setFocusable(true);
            quickMode.setOnClickListener(new View.OnClickListener()
            {
                @Override public void onClick(View v) { onSwitchTheme.run(); }
            });
            LauncherUi.attachPressMotion(quickMode);
            meta.addView(quickMode);
        }
        midCol.addView(meta);
        midCol.addView(LauncherUi.vGap(context, 5));

        final String[] lines = pal.dark ? BA_POKE_LINES_PLANA : BA_POKE_LINES_ARONA;
        final TextView speechTv = LauncherUi.text(context, lines[baPokeIdx % lines.length], compact ? 11.5f : 12.2f, pal.secondary, false);
        speechTv.setLineSpacing(LauncherUi.dp(context, 1.5f), 1f);
        midCol.addView(speechTv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        row.addView(midCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (!compact)
        {
            row.addView(LauncherUi.hGap(context, 12));
            TextView switchBtn = LauncherUi.goldButton(context, pal, pal.dark ? "切阿罗娜 ☀" : "切普拉娜 ☾", new View.OnClickListener()
            {
                @Override public void onClick(View v) { onSwitchTheme.run(); }
            });
            row.addView(switchBtn);
        }
        cardWrap.addView(row, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        cardWrap.setOnClickListener(new View.OnClickListener()
        {
            @Override public void onClick(View v)
            {
                baPokeIdx = (baPokeIdx + 1) % lines.length;
                speechTv.setText(lines[baPokeIdx]);
                LauncherUi.popBadge(avatarCluster);
                LauncherUi.popBadge(speechTv);
            }
        });
        return cardWrap;
    }
}
