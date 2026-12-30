package com.local.waylith.port;

import android.content.Context;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.Locale;

/** Workshop view construction. The host owns the download service, image requests and commands. */
final class WorkshopViews {
    private WorkshopViews() {}

    static void bindConnection(Context context, LauncherUi.Palette pal, TextView badge, LinearLayout body,
                               WorkshopConnection status, String configuration) {
        if (badge != null) {
            int bg, fg;
            switch (status.tone) {
                case FAST:      bg = pal.greenTint;  fg = pal.green;     break;
                case CONNECTED: bg = pal.accentTint; fg = pal.accent;    break;
                case PENDING:   bg = pal.orangeTint; fg = pal.orange;    break;
                default:        bg = pal.inputBg;    fg = pal.secondary; break;
            }
            badge.setText(status.badge);
            badge.setTextColor(fg);
            badge.setBackground(LauncherUi.roundRect(context, bg, 0, 99f));
        }

        body.removeAllViews();
        TextView nodes = LauncherUi.text(context, status.nodes, 12f, pal.label, true);
        nodes.setLineSpacing(LauncherUi.dp(context, 3), 1f);
        body.addView(nodes);
        TextView config = LauncherUi.text(context, configuration, 11.5f, pal.secondary, false);
        config.setLineSpacing(LauncherUi.dp(context, 3), 1f);
        config.setPadding(0, LauncherUi.dp(context, 6), 0, LauncherUi.dp(context, 10));
        body.addView(config);
    }

    static void addConnectionActions(Context context, LauncherUi.Palette pal, LinearLayout body,
                                     boolean accelerated, String connectLabel, View.OnClickListener toggle,
                                     View.OnClickListener connect, View.OnClickListener settings) {
        LinearLayout accel = LauncherUi.row(context);
        accel.setPadding(0, 0, 0, LauncherUi.dp(context, 10));
        accel.addView(LauncherUi.tintedButton(context, pal,
                accelerated ? "Steam 加速：已启用 · 点此关闭" : "Steam 加速：已关闭 · 点此启用", toggle));
        body.addView(accel);

        LinearLayout buttons = LauncherUi.row(context);
        buttons.addView(LauncherUi.tintedButton(context, pal, connectLabel, connect));
        buttons.addView(LauncherUi.hGap(context, 8));
        buttons.addView(LauncherUi.neutralButton(context, pal, "连接优化", settings));
        body.addView(buttons);
    }

    static void bindFilters(Context context, LauncherUi.Palette pal, LinearLayout row,
                            WorkshopQueuePresentation.Counts counts, boolean phone, String current,
                            java.util.function.Consumer<String> select) {
        row.removeAllViews();
        int x = LauncherUi.dp(context, phone ? 8 : 10);
        int y = LauncherUi.dp(context, phone ? 4.5f : 5);
        for (WorkshopQueuePresentation.Filter filter : WorkshopQueuePresentation.Filter.values()) {
            if (filter.ordinal() > 0) row.addView(LauncherUi.hGap(context, phone ? 4 : 6));
            boolean on = filter.key.equals(current);
            TextView chip = LauncherUi.text(context, counts.label(filter, phone), phone ? 11f : 11.5f,
                    on ? 0xFFFFFFFF : pal.secondary, true);
            chip.setBackground(LauncherUi.roundRect(context, on ? pal.accent : pal.inputBg, on ? 0 : pal.cardBorder, 99f));
            chip.setPadding(x, y, x, y);
            chip.setClickable(true);
            chip.setFocusable(true);
            chip.setOnClickListener(v -> select.accept(filter.key));
            row.addView(chip);
        }
    }

    interface ThumbnailBinder {
        void bind(ImageView image, TextView fallback, LauncherBackend.WorkshopItemInfo item, boolean large);
    }

    static final class Row
    {
        TextView chk;
        ImageView thumbIv;
        TextView thumbFallback;
        TextView titleTv;
        TextView verBadge;
        TextView reqBadge;
        TextView metaTv;
        TextView subTv;
        ProgressBar pb;
        TextView stateTag;
        TextView quickBtn;
    }

    static LinearLayout createRow(Context context, LauncherUi.Palette pal, boolean veryNarrow) {
        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(LauncherUi.tapBg(context, 0x00000000, pal.rowPressed, 0, 0f));

        Row h = new Row();
        LinearLayout row = LauncherUi.row(context);
        row.setPadding(LauncherUi.dp(context, veryNarrow ? 8 : 12), LauncherUi.dp(context, 9),
            LauncherUi.dp(context, veryNarrow ? 8 : 12), LauncherUi.dp(context, 9));

        h.chk = LauncherUi.text(context, "", 12f, 0xFFFFFFFF, true);
        h.chk.setGravity(Gravity.CENTER);
        h.chk.setClickable(true);
        h.chk.setFocusable(false);
        row.addView(h.chk, new LinearLayout.LayoutParams(LauncherUi.dp(context, 22), LauncherUi.dp(context, 22)));
        row.addView(LauncherUi.hGap(context, veryNarrow ? 7 : 10));

        FrameLayout thumbBox = new FrameLayout(context);
        thumbBox.setBackground(LauncherUi.roundRect(context, pal.inputBg, pal.cardBorder, 8f));
        thumbBox.setClipToOutline(true);
        h.thumbFallback = LauncherUi.text(context, "RW", veryNarrow ? 11f : 12f, pal.secondary, true);
        h.thumbFallback.setGravity(Gravity.CENTER);
        thumbBox.addView(h.thumbFallback, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        h.thumbIv = new ImageView(context);
        h.thumbIv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        thumbBox.addView(h.thumbIv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        int tw = LauncherUi.dp(context, veryNarrow ? 68 : 88);
        int th = LauncherUi.dp(context, veryNarrow ? 38 : 50);
        row.addView(thumbBox, new LinearLayout.LayoutParams(tw, th));
        row.addView(LauncherUi.hGap(context, veryNarrow ? 8 : 11));

        LinearLayout info = new LinearLayout(context);
        info.setOrientation(LinearLayout.VERTICAL);

        LinearLayout titleRow = LauncherUi.row(context);
        h.titleTv = LauncherUi.text(context, "", 13.5f, pal.label, true);
        h.titleTv.setSingleLine(true);
        h.titleTv.setEllipsize(TextUtils.TruncateAt.END);
        titleRow.addView(h.titleTv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        h.verBadge = LauncherUi.tag(context, "", pal.greenTint, pal.green);
        h.verBadge.setVisibility(View.GONE);
        LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        vlp.leftMargin = LauncherUi.dp(context, 5);
        titleRow.addView(h.verBadge, vlp);
        h.reqBadge = LauncherUi.tag(context, "前置", pal.accentTint, pal.accent);
        h.reqBadge.setVisibility(View.GONE);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.leftMargin = LauncherUi.dp(context, 5);
        titleRow.addView(h.reqBadge, rlp);
        info.addView(titleRow);

        h.metaTv = LauncherUi.text(context, "", 11f, pal.secondary, false);
        h.metaTv.setSingleLine(true);
        h.metaTv.setEllipsize(TextUtils.TruncateAt.END);
        h.metaTv.setPadding(0, LauncherUi.dp(context, 2), 0, 0);
        info.addView(h.metaTv);

        h.subTv = LauncherUi.text(context, "", 11f, pal.tertiary, false);
        h.subTv.setSingleLine(true);
        h.subTv.setEllipsize(TextUtils.TruncateAt.END);
        h.subTv.setPadding(0, LauncherUi.dp(context, 2), 0, 0);
        info.addView(h.subTv);

        h.pb = LauncherUi.appleProgressBar(context, pal);
        LinearLayout.LayoutParams pblp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, LauncherUi.dp(context, 4));
        pblp.topMargin = LauncherUi.dp(context, 5);
        h.pb.setVisibility(View.GONE);
        info.addView(h.pb, pblp);

        row.addView(info, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(LauncherUi.hGap(context, 8));

        h.quickBtn = LauncherUi.text(context, "", 11f, pal.accent, true);
        h.quickBtn.setBackground(LauncherUi.roundRect(context, pal.accentTint, 0, 8f));
        h.quickBtn.setPadding(LauncherUi.dp(context, 8), LauncherUi.dp(context, 4),
            LauncherUi.dp(context, 8), LauncherUi.dp(context, 4));
        h.quickBtn.setClickable(true);
        h.quickBtn.setFocusable(false);
        LinearLayout.LayoutParams qlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        qlp.rightMargin = LauncherUi.dp(context, 6);
        row.addView(h.quickBtn, qlp);

        h.stateTag = LauncherUi.tag(context, "", pal.inputBg, pal.secondary);
        row.addView(h.stateTag);

        root.addView(row);
        root.addView(LauncherUi.insetDivider(context, pal));
        root.setTag(h);
        return root;
    }

    static void bindRow(Context context, LauncherUi.Palette pal, Row h, LauncherBackend.WorkshopItemInfo it,
                        boolean isBusyItem, WorkshopPresentation workshopDisplay, ThumbnailBinder thumbnails) {
        String title = workshopDisplay.title(it);
        h.titleTv.setText(title);
        h.thumbFallback.setText(!title.isEmpty() ? title.substring(0, 1).toUpperCase(Locale.US) : "W");
        thumbnails.bind(h.thumbIv, h.thumbFallback, it, false);

        String tagsStr = workshopDisplay.tags(it);
        String verFlag = WorkshopPresentation.versionTag(tagsStr);
        if ("1.7".equals(verFlag))
        {
            h.verBadge.setText("1.7");
            h.verBadge.setTextColor(pal.green);
            h.verBadge.setBackground(LauncherUi.roundRect(context, pal.greenTint, 0, 99f));
            h.verBadge.setVisibility(View.VISIBLE);
        }
        else if ("old".equals(verFlag))
        {
            h.verBadge.setText("旧版");
            h.verBadge.setTextColor(pal.orange);
            h.verBadge.setBackground(LauncherUi.roundRect(context, pal.orangeTint, 0, 99f));
            h.verBadge.setVisibility(View.VISIBLE);
        }
        else
        {
            h.verBadge.setVisibility(View.GONE);
        }
        h.reqBadge.setVisibility(!it.requiredBy.isEmpty() ? View.VISIBLE : View.GONE);

        long sz = workshopDisplay.size(it);
        long upd = workshopDisplay.updated(it);
        long subs = workshopDisplay.subscriptions(it);
        StringBuilder meta = new StringBuilder("ID ").append(it.id);
        if (sz > 0L) meta.append(" · ").append(LauncherBackend.formatBytes(sz));
        String updStr = LauncherBackend.formatUnixYearMonth(upd);
        if (!updStr.isEmpty()) meta.append(" · ").append(updStr);
        String subCnt = LauncherBackend.formatCompactCount(subs);
        if (!subCnt.isEmpty()) meta.append(" · ").append(subCnt).append("订阅");
        h.metaTv.setText(meta.toString());

        if ("Downloading".equals(it.state) || "Installing".equals(it.state))
        {
            String spd = LauncherBackend.formatSpeed(it.speedBytesPerSec);
            String dlTxt = it.downloadedBytes > 0L && sz > 0L
                ? (LauncherBackend.formatBytes(it.downloadedBytes) + " / " + LauncherBackend.formatBytes(sz))
                : WorkshopPresentation.stateLabel(it);
            h.subTv.setText(spd.isEmpty() ? dlTxt : (dlTxt + " · " + spd));
            h.subTv.setTextColor(pal.accent);
            h.subTv.setVisibility(View.VISIBLE);
            h.pb.setVisibility(View.VISIBLE);
            h.pb.setProgress(Math.max(2, Math.min(100, Math.round(it.progress * 100f))));
        }
        else if (!it.error.isEmpty())
        {
            h.subTv.setText(it.error);
            h.subTv.setTextColor("Failed".equals(it.state) ? pal.red : pal.orange);
            h.subTv.setVisibility(View.VISIBLE);
            h.pb.setVisibility(View.GONE);
        }
        else
        {
            String summary = workshopDisplay.summary(it);
            if (!summary.isEmpty())
            {
                h.subTv.setText(summary);
                h.subTv.setTextColor(pal.tertiary);
                h.subTv.setVisibility(View.VISIBLE);
            }
            else
            {
                h.subTv.setVisibility(View.GONE);
            }
            h.pb.setVisibility(View.GONE);
        }

        String sLbl = WorkshopPresentation.stateLabel(it);
        int sBg = pal.inputBg, sFg = pal.secondary;
        if ("Done".equals(it.state) || "Installed".equals(it.state)) { sBg = pal.greenTint; sFg = pal.green; }
        else if (isBusyItem) { sBg = pal.accentTint; sFg = pal.accent; }
        else if ("Outdated".equals(it.state)) { sBg = pal.orangeTint; sFg = pal.orange; }
        else if ("Failed".equals(it.state)) { sBg = pal.redTint; sFg = pal.red; }
        h.stateTag.setText(sLbl);
        h.stateTag.setTextColor(sFg);
        h.stateTag.setBackground(LauncherUi.roundRect(context, sBg, 0, 99f));
    }

    static LinearLayout details(Context context, LauncherUi.Palette pal, LauncherBackend.WorkshopItemInfo item,
                                boolean shortHeight, boolean narrow, WorkshopPresentation workshopDisplay,
                                ThumbnailBinder thumbnails) {
        int screenH = context.getResources().getDisplayMetrics().heightPixels;
        final int maxBodyH = Math.round(screenH * (shortHeight ? 0.56f : 0.66f));
        int heroH = Math.min(LauncherUi.dp(context, 200), Math.max(LauncherUi.dp(context, 108), Math.round(screenH * 0.28f)));

        LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(LauncherUi.roundRect(context, pal.card, pal.cardBorder, 16f));

        ScrollView sv = new ScrollView(context)
        {
            @Override protected void onMeasure(int wSpec, int hSpec)
            {
                super.onMeasure(wSpec, MeasureSpec.makeMeasureSpec(maxBodyH, View.MeasureSpec.AT_MOST));
            }
        };
        sv.setVerticalScrollBarEnabled(false);
        LinearLayout body = new LinearLayout(context);
        body.setOrientation(LinearLayout.VERTICAL);
        int bPad = LauncherUi.dp(context, narrow ? 14 : 18);
        body.setPadding(bPad, bPad, bPad, LauncherUi.dp(context, 14));

        // Large 16:9 Preview Banner
        FrameLayout hero = new FrameLayout(context);
        hero.setBackground(LauncherUi.roundRect(context, pal.inputBg, pal.cardBorder, 12f));
        hero.setClipToOutline(true);
        String title = workshopDisplay.title(item);
        TextView heroFallback = LauncherUi.text(context, !title.isEmpty() ? title.substring(0, 1).toUpperCase(Locale.US) : "RW", 24f, pal.secondary, true);
        heroFallback.setGravity(Gravity.CENTER);
        hero.addView(heroFallback, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        ImageView heroIv = new ImageView(context);
        heroIv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        hero.addView(heroIv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        thumbnails.bind(heroIv, heroFallback, item, true);
        body.addView(hero, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, heroH));
        body.addView(LauncherUi.vGap(context, 12));

        LinearLayout titleRow = LauncherUi.row(context);
        titleRow.addView(LauncherUi.text(context, title, 16.5f, pal.label, true),
            new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        titleRow.addView(LauncherUi.hGap(context, 8));
        titleRow.addView(LauncherUi.tag(context, WorkshopPresentation.stateLabel(item), pal.accentTint, pal.accent));
        body.addView(titleRow);

        String tagsCsv = workshopDisplay.tags(item);
        if (!tagsCsv.isEmpty())
        {
            HorizontalScrollView tsv = new HorizontalScrollView(context);
            tsv.setHorizontalScrollBarEnabled(false);
            LinearLayout trow = LauncherUi.row(context);
            trow.setPadding(0, LauncherUi.dp(context, 8), 0, 0);
            String[] parts = tagsCsv.split(",");
            for (int i = 0; i < parts.length; i++)
            {
                String t = parts[i].trim();
                if (t.isEmpty()) continue;
                boolean is17 = "1.7".equals(t);
                trow.addView(LauncherUi.tag(context, t, is17 ? pal.greenTint : pal.inputBg, is17 ? pal.green : pal.secondary));
                if (i < parts.length - 1) trow.addView(LauncherUi.hGap(context, 5));
            }
            tsv.addView(trow);
            body.addView(tsv);
        }

        long sz = workshopDisplay.size(item);
        long upd = workshopDisplay.updated(item);
        long subs = workshopDisplay.subscriptions(item);
        StringBuilder meta = new StringBuilder("Steam ID: ").append(item.id);
        if (sz > 0L) meta.append("  ·  大小: ").append(LauncherBackend.formatBytes(sz));
        String updStr = LauncherBackend.formatUnixYearMonth(upd);
        if (!updStr.isEmpty()) meta.append("  ·  更新: ").append(updStr);
        String subCnt = LauncherBackend.formatCompactCount(subs);
        if (!subCnt.isEmpty()) meta.append("  ·  订阅: ").append(subCnt);
        TextView mTv = LauncherUi.text(context, meta.toString(), 12f, pal.secondary, false);
        mTv.setPadding(0, LauncherUi.dp(context, 8), 0, 0);
        body.addView(mTv);

        if (!item.requiredBy.isEmpty())
        {
            TextView reqTv = LauncherUi.text(context, "依赖来源：前置需求自工坊物品 " + item.requiredBy, 12f, pal.accent, true);
            reqTv.setPadding(0, LauncherUi.dp(context, 6), 0, 0);
            body.addView(reqTv);
        }

        String summary = workshopDisplay.summary(item);
        if (!summary.isEmpty())
        {
            TextView sumTv = LauncherUi.text(context, summary, 12.5f, pal.label, false);
            sumTv.setLineSpacing(LauncherUi.dp(context, 4), 1f);
            sumTv.setBackground(LauncherUi.roundRect(context, pal.inputBg, 0, 10f));
            sumTv.setPadding(LauncherUi.dp(context, 12), LauncherUi.dp(context, 10), LauncherUi.dp(context, 12), LauncherUi.dp(context, 10));
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            slp.topMargin = LauncherUi.dp(context, 10);
            body.addView(sumTv, slp);
        }

        if (!item.error.isEmpty())
        {
            boolean failed = "Failed".equals(item.state);
            TextView errTv = LauncherUi.text(context, item.error, 12f, failed ? pal.red : pal.orange, false);
            errTv.setBackground(LauncherUi.roundRect(context, failed ? pal.redTint : pal.orangeTint, 0, 10f));
            errTv.setPadding(LauncherUi.dp(context, 12), LauncherUi.dp(context, 9), LauncherUi.dp(context, 12), LauncherUi.dp(context, 9));
            LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            elp.topMargin = LauncherUi.dp(context, 10);
            body.addView(errTv, elp);
        }

        sv.addView(body);
        card.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        card.addView(LauncherUi.fullDivider(context, pal));
        return card;
    }

    static LinearLayout choices(Context context, LauncherUi.Palette pal, String[] labels, String[] values,
                                String[] selectedHolder, Runnable onPicked)
    {
        HorizontalScrollView hsv = new HorizontalScrollView(context);
        hsv.setHorizontalScrollBarEnabled(false);
        final LinearLayout row = LauncherUi.row(context);
        final TextView[] btns = new TextView[values.length];
        for (int i = 0; i < values.length; i++)
        {
            final int idx = i;
            TextView tv = LauncherUi.text(context, labels[i], 12f, pal.label, true);
            tv.setClickable(true);
            tv.setFocusable(true);
            tv.setPadding(LauncherUi.dp(context, 11), LauncherUi.dp(context, 6), LauncherUi.dp(context, 11), LauncherUi.dp(context, 6));
            btns[i] = tv;
            tv.setOnClickListener(new View.OnClickListener()
            {
                @Override public void onClick(View v)
                {
                    selectedHolder[0] = values[idx];
                    for (int k = 0; k < btns.length; k++)
                    {
                        boolean on = values[k].equals(selectedHolder[0]);
                        btns[k].setTextColor(on ? 0xFFFFFFFF : pal.secondary);
                        btns[k].setBackground(LauncherUi.roundRect(context, on ? pal.accent : pal.inputBg, on ? 0 : pal.cardBorder, 99f));
                    }
                    if (onPicked != null) onPicked.run();
                }
            });
            boolean initOn = values[i].equals(selectedHolder[0]);
            tv.setTextColor(initOn ? 0xFFFFFFFF : pal.secondary);
            tv.setBackground(LauncherUi.roundRect(context, initOn ? pal.accent : pal.inputBg, initOn ? 0 : pal.cardBorder, 99f));
            row.addView(tv);
            if (i < values.length - 1) row.addView(LauncherUi.hGap(context, 6));
        }
        LinearLayout wrap = new LinearLayout(context);
        wrap.setOrientation(LinearLayout.VERTICAL);
        hsv.addView(row);
        wrap.addView(hsv);
        return wrap;
    }
}
