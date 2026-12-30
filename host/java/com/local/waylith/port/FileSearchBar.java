package com.local.waylith.port;

import android.content.Context;
import android.text.TextUtils;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.function.Consumer;

import static com.local.waylith.port.LauncherUi.dp;

/** Common path and query layout. Only the persistent browser attaches a live watcher. */
final class FileSearchBar {
    final LinearLayout root;
    final TextView path;
    final EditText input;
    final TextView clear;

    static FileSearchBar live(Context c, LauncherUi.Palette pal, boolean compact, String query,
                              View.OnClickListener copy, View.OnClickListener clear) {
        return new FileSearchBar(c, pal, compact, "", query, copy, null, clear);
    }

    static FileSearchBar manual(Context c, LauncherUi.Palette pal, String path, String query,
                                View.OnClickListener copy, Consumer<String> apply, View.OnClickListener clear) {
        return new FileSearchBar(c, pal, false, path, query, copy, apply, clear);
    }

    private FileSearchBar(Context c, LauncherUi.Palette pal, boolean compact, String initialPath, String query,
                          View.OnClickListener copy, Consumer<String> apply, View.OnClickListener reset) {
        boolean live = apply == null;
        root = new LinearLayout(c);
        root.setOrientation(LinearLayout.VERTICAL);
        pad(root, dp(c, live ? (compact ? 12 : 14) : 16), dp(c, live ? 7 : 10));

        LinearLayout pill = LauncherUi.row(c);
        pill.setBackground(LauncherUi.roundRect(c, pal.inputBg, 0, live ? 9f : 10f));
        pad(pill, dp(c, live ? 10 : 12), dp(c, live ? 6 : 7.5f));
        pill.setClickable(true);
        pill.setFocusable(true);
        pill.setOnClickListener(copy);
        path = LauncherUi.text(c, initialPath, live ? 11f : 11.5f, pal.secondary, false);
        path.setTypeface(LauncherUi.FONT_MONO);
        path.setSingleLine(true);
        path.setEllipsize(TextUtils.TruncateAt.START);
        pill.addView(path, fill());
        pill.addView(LauncherUi.hGap(c, 8));
        pill.addView(LauncherUi.text(c, "点按复制", live ? 10.5f : 11f, pal.accent, true));
        root.addView(pill);
        root.addView(LauncherUi.vGap(c, live ? 6 : 8));

        LinearLayout row = LauncherUi.row(c);
        input = LauncherUi.input(c, pal, live ? "实时筛选文件名或模组名…" : "筛选文件名或模组名…", query, false);
        if (live) {
            input.setTextSize(12.5f);
            pad(input, dp(c, 11), dp(c, 7));
        }
        row.addView(input, fill());
        if (live) {
            clear = LauncherUi.neutralButton(c, pal, "清空", reset);
            pad(clear, dp(c, 10), dp(c, 6));
            clear.setTextSize(11.5f);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.leftMargin = dp(c, 6);
            row.addView(clear, lp);
        } else {
            row.addView(LauncherUi.hGap(c, 8));
            row.addView(LauncherUi.neutralButton(c, pal, "筛选", v -> apply.accept(input.getText().toString().trim())));
            if (query.isEmpty()) {
                clear = null;
            } else {
                row.addView(LauncherUi.hGap(c, 6));
                clear = LauncherUi.neutralButton(c, pal, "清空", reset);
                row.addView(clear);
            }
        }
        root.addView(row);
    }

    private static void pad(View view, int x, int y) {
        view.setPadding(x, y, x, y);
    }

    private static LinearLayout.LayoutParams fill() {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
    }
}
