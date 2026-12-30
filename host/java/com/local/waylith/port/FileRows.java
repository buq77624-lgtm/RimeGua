package com.local.waylith.port;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.TextView;

import java.text.DateFormat;
import java.util.Date;

import com.local.waylith.port.LauncherBackend.FileEntry;
import com.local.waylith.port.StorageViews.FileRow;

/** Common file labels and selection styling for both directory layouts. */
final class FileRows {
    private FileRows() {}

    static String title(FileEntry entry, String display) {
        return display != null && !display.equals(entry.name) ? display + "  (" + entry.name + ")" : entry.name;
    }

    static String subtitle(FileEntry entry, DateFormat dates, boolean withLocation) {
        String date = dates.format(new Date(entry.lastModified));
        if (entry.isDir) return (entry.childCount >= 0 ? "文件夹 · " + entry.childCount + " 项 · " : "文件夹 · ") + date;
        String location = entry.displayLocation;
        return LauncherBackend.formatBytes(entry.sizeBytes) + " · " + date
                + (withLocation && location != null && !location.isEmpty() ? " · " + location : "");
    }

    static void check(Context c, LauncherUi.Palette pal, TextView badge, boolean locked, boolean selected) {
        if (locked) {
            badge.setText("—");
            badge.setTextColor(pal.tertiary);
            badge.setBackground(LauncherUi.roundRect(c, pal.inputBg, pal.separator, 14f));
            return;
        }
        badge.setText(selected ? "✓" : "");
        if (selected) badge.setTextColor(0xFFFFFFFF);
        GradientDrawable dot = new GradientDrawable();
        dot.setShape(GradientDrawable.RECTANGLE);
        dot.setCornerRadius(LauncherUi.dp(c, 14f));
        dot.setColor(selected ? pal.accent : pal.inputBg);
        dot.setStroke(LauncherUi.dp(c, 2f), pal.accent);
        badge.setBackground(dot);
    }

    static void bind(Context c, LauncherUi.Palette pal, FileRow row, String display, DateFormat dates,
                     boolean multi, boolean locked, boolean selected, boolean anchor) {
        if (anchor || selected)
            row.row.setBackground(LauncherUi.roundRect(c, pal.accentTint, anchor ? pal.accent : 0, 0f));
        else row.row.setBackground(LauncherUi.tapBg(c, 0x00000000, pal.rowPressed, 0, 0f));

        FileEntry entry = row.boundEntry;
        row.title.setText(title(entry, display));
        row.title.setTypeface(null, entry.isDir ? Typeface.BOLD : Typeface.NORMAL);
        row.subtitle.setText(subtitle(entry, dates, true));
        row.btnMore.setVisibility(!multi && !locked ? View.VISIBLE : View.GONE);
        row.chevron.setVisibility(!multi && locked ? View.VISIBLE : View.GONE);
        row.checkBadge.setVisibility(multi ? View.VISIBLE : View.GONE);
        if (multi) check(c, pal, row.checkBadge, locked, selected);
    }
}
