package com.local.waylith.port;

import android.content.Context;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.io.File;
import java.util.List;

/** Directory summary, backup metrics and file row layout. All file actions belong to the host. */
final class StorageViews {
    private StorageViews() {}

    interface OpenDirectory { void open(File directory); }
    interface EntryActions { void show(LauncherBackend.FileEntry entry); }

    static LinearLayout summary(Context context, LauncherUi.Palette pal, View header,
                                LauncherBackend.StorageBreakdown storageBreakdown,
                                List<LauncherBackend.DirShortcut> shortcuts,
                                File currentBrowseDir, OpenDirectory onOpen) {
        LinearLayout leftCol = LauncherUi.groupCard(context, pal);
        String freeStr = storageBreakdown != null ? ("可用 " + LauncherBackend.formatBytes(storageBreakdown.deviceFreeBytes)) : "统计中…";
        leftCol.addView(header);
        leftCol.addView(LauncherUi.fullDivider(context, pal));

        LinearLayout barPad = new LinearLayout(context);
        barPad.setOrientation(LinearLayout.VERTICAL);
        barPad.setPadding(LauncherUi.dp(context, 16), LauncherUi.dp(context, 12), LauncherUi.dp(context, 16), LauncherUi.dp(context, 12));

        LinearLayout statHead = LauncherUi.row(context);
        String totalStr = storageBreakdown != null ? LauncherBackend.formatBytes(storageBreakdown.totalAppBytes) : "统计中…";
        statHead.addView(LauncherUi.text(context, totalStr, 17.5f, pal.label, true),
            new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        statHead.addView(LauncherUi.tag(context, freeStr, pal.greenTint, pal.green));
        barPad.addView(statHead);
        barPad.addView(LauncherUi.vGap(context, 8));

        if (storageBreakdown != null)
        {
            int cMods   = pal.accent;
            int cCore   = pal.dark ? 0xFF64748B : 0xFF334155;
            int cCache  = pal.orange;
            int cSaves  = pal.green;
            int cOther  = pal.separator;
            barPad.addView(LauncherUi.storageBar(context, pal,
                new long[] { storageBreakdown.modsBytes, storageBreakdown.gameCoreBytes, storageBreakdown.cacheBytes, storageBreakdown.savesBytes, storageBreakdown.versionsBytes + storageBreakdown.otherBytes },
                new int[]  { cMods, cCore, cCache, cSaves, cOther }));
            barPad.addView(LauncherUi.vGap(context, 8));

            LinearLayout legend = LauncherUi.row(context);
            addLegendItem(context, pal, legend, cMods,  "模组 " + LauncherBackend.formatBytes(storageBreakdown.modsBytes));
            addLegendItem(context, pal, legend, cCore,  "本体 " + LauncherBackend.formatBytes(storageBreakdown.gameCoreBytes));
            addLegendItem(context, pal, legend, cCache, "缓存 " + LauncherBackend.formatBytes(storageBreakdown.cacheBytes));
            addLegendItem(context, pal, legend, cSaves, "存档 " + LauncherBackend.formatBytes(storageBreakdown.savesBytes));
            barPad.addView(LauncherLayout.scrollWrap(context, legend));
        }
        else
        {
            barPad.addView(LauncherUi.text(context, "首次正在建立体积缓存，后续瞬开无需重扫…", 11.5f, pal.secondary, false));
        }
        leftCol.addView(barPad);

        for (final LauncherBackend.DirShortcut sc : shortcuts)
        {
            if ("mods".equals(sc.key) || "mod_backups".equals(sc.key) || "cache".equals(sc.key))
            {
                String secLabel = "mods".equals(sc.key) ? "核心目录"
                    : ("mod_backups".equals(sc.key) ? "备份与导出" : "缓存与诊断");
                TextView secTv = LauncherUi.text(context, secLabel, 11f, pal.tertiary, true);
                secTv.setBackground(LauncherUi.roundRect(context, pal.inputBg, 0, 0f));
                secTv.setPadding(LauncherUi.dp(context, 14), LauncherUi.dp(context, 6), LauncherUi.dp(context, 14), LauncherUi.dp(context, 6));
                leftCol.addView(LauncherUi.fullDivider(context, pal));
                leftCol.addView(secTv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                leftCol.addView(LauncherUi.fullDivider(context, pal));
            }
            else
            {
                leftCol.addView(LauncherUi.insetDivider(context, pal));
            }
            boolean isCur = currentBrowseDir != null && currentBrowseDir.equals(sc.dir);
            boolean isHighlightZip = ("mod_backups".equals(sc.key) || "mod_exports".equals(sc.key)) && sc.itemCount > 0;
            LinearLayout row = LauncherUi.row(context);
            row.setBackground(isCur
                ? LauncherUi.roundRect(context, pal.accentTint, 0, 0f)
                : LauncherUi.tapBg(context, 0x00000000, pal.rowPressed, 0, 0f));
            row.setPadding(LauncherUi.dp(context, 12), LauncherUi.dp(context, 10), LauncherUi.dp(context, 14), LauncherUi.dp(context, 10));
            row.setClickable(true);
            row.setFocusable(true);
            row.setOnClickListener(new View.OnClickListener()
            {
                @Override public void onClick(View v)
                {
                    onOpen.open(sc.dir);
                }
            });

            View indicator = new View(context);
            indicator.setBackground(LauncherUi.roundRect(context, isCur ? pal.accent : 0x00000000, 0, 2f));
            row.addView(indicator, new LinearLayout.LayoutParams(LauncherUi.dp(context, 3), LauncherUi.dp(context, 18)));
            row.addView(LauncherUi.hGap(context, 9));

            TextView scTitle = LauncherUi.text(context, sc.title, 13.5f, isCur ? pal.accent : pal.label, isCur || isHighlightZip);
            scTitle.setSingleLine(true);
            scTitle.setEllipsize(TextUtils.TruncateAt.END);
            row.addView(scTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(LauncherUi.hGap(context, 6));

            row.addView(LauncherUi.text(context, sc.itemCount + " 项", 11.5f, isHighlightZip ? pal.accent : pal.tertiary, isHighlightZip));
            row.addView(LauncherUi.hGap(context, 10));
            String sizeLabel = sc.bytes >= 0L ? LauncherBackend.formatBytes(sc.bytes) : "…";
            row.addView(LauncherUi.text(context, sizeLabel, 12.5f, isCur ? pal.label : pal.secondary, true));
            leftCol.addView(row);
        }
        return leftCol;
    }

    private static void addLegendItem(Context context, LauncherUi.Palette pal, LinearLayout parent, int dotColor, String label)
    {
        LinearLayout item = LauncherUi.row(context);
        View dot = new View(context);
        dot.setBackground(LauncherUi.roundRect(context, dotColor, 0, 4f));
        item.addView(dot, new LinearLayout.LayoutParams(LauncherUi.dp(context, 8), LauncherUi.dp(context, 8)));
        item.addView(LauncherUi.hGap(context, 5));
        item.addView(LauncherUi.text(context, label, 11f, pal.secondary, false));
        item.addView(LauncherUi.hGap(context, 12));
        parent.addView(item);
    }

    static View backupMetricCard(Context context, LauncherUi.Palette pal,
                                 String label, String value, String sub, boolean accent, View.OnClickListener onClick)
    {
        LinearLayout box = new LinearLayout(context);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setPadding(LauncherUi.dp(context, 6), LauncherUi.dp(context, 9), LauncherUi.dp(context, 6), LauncherUi.dp(context, 9));
        box.setBackground(LauncherUi.tapBg(context, accent ? pal.accentTint : pal.inputBg, pal.rowPressed, pal.separator, 10f));
        box.setClickable(true);
        box.setFocusable(true);
        box.setOnClickListener(onClick);
        box.addView(LauncherUi.text(context, value, 16f, accent ? pal.accent : pal.label, true));
        TextView lbl = LauncherUi.text(context, label, 11f, pal.secondary, true);
        lbl.setSingleLine(true);
        lbl.setPadding(0, LauncherUi.dp(context, 2), 0, 0);
        box.addView(lbl);
        TextView subTv = LauncherUi.text(context, sub, 9.5f, pal.tertiary, false);
        subTv.setSingleLine(true);
        subTv.setEllipsize(TextUtils.TruncateAt.END);
        subTv.setPadding(0, LauncherUi.dp(context, 1), 0, 0);
        box.addView(subTv);
        return box;
    }

    static void addBackupSectionHeader(Context context, LauncherUi.Palette pal,
                                       LinearLayout parent, String title, View rightAction)
    {
        LinearLayout r = LauncherUi.row(context);
        r.setBackground(LauncherUi.roundRect(context, pal.inputBg, 0, 0f));
        r.setPadding(LauncherUi.dp(context, 16), LauncherUi.dp(context, 8), LauncherUi.dp(context, 14), LauncherUi.dp(context, 8));
        r.addView(LauncherUi.text(context, title, 12.5f, pal.secondary, true),
            new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (rightAction != null) r.addView(rightAction);
        parent.addView(r);
    }

    static final class FileRow
    {
        LinearLayout row;
        FrameLayout thumbWrap;
        ImageView thumbIv;
        TextView thumbFallback;
        TextView extBadge;
        TextView title;
        TextView subtitle;
        TextView btnMore;
        TextView chevron;
        TextView checkBadge;
        LauncherBackend.FileEntry boundEntry;
        int boundPos;
    }

    private static void thumbnail(Context context, LauncherUi.Palette pal, FileRow vh) {
        vh.thumbWrap = new FrameLayout(context);
        vh.thumbWrap.setBackground(LauncherUi.roundRect(context, pal.inputBg, pal.separator, 8f));
        vh.thumbWrap.setClipToOutline(true);

        vh.thumbFallback = new TextView(context);
        vh.thumbFallback.setText("DIR");
        vh.thumbFallback.setTextSize(10f);
        vh.thumbFallback.setTypeface(LauncherUi.FONT_MONO, android.graphics.Typeface.BOLD);
        vh.thumbFallback.setTextColor(pal.accent);
        vh.thumbFallback.setGravity(Gravity.CENTER);
        vh.thumbFallback.setBackground(LauncherUi.roundRect(context, pal.accentTint, 0, 8f));

        vh.thumbIv = new ImageView(context);
        vh.thumbIv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        vh.thumbIv.setVisibility(View.GONE);

        vh.thumbWrap.addView(vh.thumbFallback, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        vh.thumbWrap.addView(vh.thumbIv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private static void addLabels(Context context, LauncherUi.Palette pal, FileRow vh,
                                  String title, String subtitle, boolean directory) {
        LinearLayout info = new LinearLayout(context);
        info.setOrientation(LinearLayout.VERTICAL);
        vh.title = LauncherUi.text(context, title, 13.5f, pal.label, directory);
        vh.title.setSingleLine(true);
        vh.title.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        info.addView(vh.title);
        vh.subtitle = LauncherUi.text(context, subtitle, 11.5f, pal.secondary, false);
        vh.subtitle.setSingleLine(true);
        vh.subtitle.setEllipsize(TextUtils.TruncateAt.END);
        vh.subtitle.setPadding(0, LauncherUi.dp(context, 2), 0, 0);
        info.addView(vh.subtitle);
        vh.row.addView(info, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    }

    interface Thumbnail { void bind(ImageView image, TextView fallback, File directory); }

    /** One renderer per inline list. Only create the controls visible in this mode. */
    static final class InlineRows {
        private final Context context;
        private final LauncherUi.Palette pal;
        private final java.text.DateFormat dates;
        private final Thumbnail thumbnails;
        private final EntryActions actions;
        private final int width, height;

        InlineRows(Context context, LauncherUi.Palette pal, boolean compact, java.text.DateFormat dates,
                   Thumbnail thumbnails, EntryActions actions) {
            this.context = context;
            this.pal = pal;
            this.dates = dates;
            this.thumbnails = thumbnails;
            this.actions = actions;
            width = LauncherUi.dp(context, compact ? 50 : 60);
            height = LauncherUi.dp(context, compact ? 32 : 38);
        }

        TextView populate(LinearLayout row, LauncherBackend.FileEntry entry, String displayName,
                          boolean showThumbs, boolean multi, boolean locked) {
            FileRow views = new FileRow();
            views.row = row;
            if (showThumbs && entry.isDir) {
                thumbnail(context, pal, views);
                thumbnails.bind(views.thumbIv, views.thumbFallback, entry.file);
                row.addView(views.thumbWrap, new LinearLayout.LayoutParams(width, height));
                row.addView(LauncherUi.hGap(context, 10));
            } else {
                row.addView(LauncherUi.extBadge(context, pal, entry.extTag, entry.isDir));
                row.addView(LauncherUi.hGap(context, 12));
            }

            addLabels(context, pal, views, FileRows.title(entry, displayName),
                    FileRows.subtitle(entry, dates, false), entry.isDir);
            if (multi) {
                row.addView(LauncherUi.hGap(context, 10));
                TextView check = new TextView(context);
                int size = LauncherUi.dp(context, 28);
                check.setGravity(Gravity.CENTER);
                check.setTextSize(15f);
                check.setTypeface(null, android.graphics.Typeface.BOLD);
                row.addView(check, new LinearLayout.LayoutParams(size, size));
                return check;
            }
            if (locked) {
                row.addView(LauncherUi.text(context, "›", 16f, pal.tertiary, false));
            } else {
                row.addView(LauncherUi.hGap(context, 8));
                row.addView(LauncherUi.neutralButton(context, pal, "···", v -> actions.show(entry)));
            }
            return null;
        }
    }

    static FileRow fileRow(Context context, LauncherUi.Palette pal, boolean compactRow, EntryActions actions) {
        FileRow vh = new FileRow();
        LinearLayout row = LauncherUi.row(context);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(LauncherUi.dp(context, compactRow ? 12 : 14), LauncherUi.dp(context, 8.5f),
            LauncherUi.dp(context, compactRow ? 12 : 14), LauncherUi.dp(context, 8.5f));
        vh.row = row;

        int thumbW = LauncherUi.dp(context, compactRow ? 52 : 60);
        int thumbH = LauncherUi.dp(context, compactRow ? 34 : 38);
        thumbnail(context, pal, vh);
        LinearLayout.LayoutParams twLp = new LinearLayout.LayoutParams(thumbW, thumbH);
        twLp.rightMargin = LauncherUi.dp(context, 10);
        row.addView(vh.thumbWrap, twLp);

        vh.extBadge = LauncherUi.extBadge(context, pal, "FILE", false);
        LinearLayout.LayoutParams ebLp = new LinearLayout.LayoutParams(LauncherUi.dp(context, 44), LauncherUi.dp(context, 24));
        ebLp.rightMargin = LauncherUi.dp(context, 10);
        row.addView(vh.extBadge, ebLp);

        addLabels(context, pal, vh, "", "", false);

        vh.btnMore = LauncherUi.neutralButton(context, pal, "···", new View.OnClickListener()
        {
            @Override public void onClick(View v)
            {
                if (vh.boundEntry != null) actions.show(vh.boundEntry);
            }
        });
        LinearLayout.LayoutParams mLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mLp.leftMargin = LauncherUi.dp(context, 8);
        row.addView(vh.btnMore, mLp);

        vh.chevron = LauncherUi.text(context, "›", 16f, pal.tertiary, false);
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cLp.leftMargin = LauncherUi.dp(context, 8);
        row.addView(vh.chevron, cLp);

        // Prominent RIGHT-SIDE select_handle (28dp circle) — plugs straight into DragReorderListView swipe-select!
        vh.checkBadge = LauncherUi.text(context, "", 15f, 0xFFFFFFFF, true);
        vh.checkBadge.setTag("select_handle");
        vh.checkBadge.setGravity(Gravity.CENTER);
        vh.checkBadge.setVisibility(View.GONE);
        LinearLayout.LayoutParams chkLp = new LinearLayout.LayoutParams(
            LauncherUi.dp(context, 28), LauncherUi.dp(context, 28));
        chkLp.leftMargin = LauncherUi.dp(context, 10);
        row.addView(vh.checkBadge, chkLp);

        row.setClickable(true);
        row.setFocusable(true);
        return vh;
    }

    static String folderLabel(String uri)
    {
        try
        {
            String id = DocumentsContract.getTreeDocumentId(Uri.parse(uri));
            return id == null || id.isEmpty() ? uri : id.replace(':', '/');
        }
        catch (Throwable e)
        {
            return uri;
        }
    }

    /** What a row says about itself at the end of its name: 本机 / 已安装 / 安装包. */
    static String launcherSuffix(LauncherScan.Copy copy)
    {
        if (!copy.isFile) return copy.self ? "本机" : "已安装";
        if (copy.self) return "安装包 · 同包名";
        return copy.installed ? "安装包 · 同名已装" : "安装包";
    }
}
