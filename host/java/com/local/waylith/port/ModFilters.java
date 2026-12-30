package com.local.waylith.port;

import android.content.Context;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.function.Consumer;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;
import static com.local.waylith.port.LauncherUi.dp;

/** Mod search boxes and the enabled pane's filter tabs. Query state belongs to the caller. */
final class ModFilters {
    final LinearLayout controls;
    private final LinearLayout tabs;
    private final boolean portrait;
    private final LauncherUi.SegmentListener onMode;
    private LauncherUi.Palette lastPalette;
    private String lastMode;
    private int lastCount = -1;

    static LinearLayout inactive(Context c, LauncherUi.Palette pal, String query, Consumer<String> onSearch) {
        LinearLayout row = search(c, pal, "实时筛选未启用模组 / ID / 作者…", query, onSearch);
        pad(row, 12, 8);
        return row;
    }

    ModFilters(Context c, LauncherUi.Palette pal, boolean portrait, boolean compact, boolean shortHeight,
               String query, Consumer<String> onSearch, LauncherUi.SegmentListener onMode) {
        this.portrait = portrait;
        this.onMode = onMode;
        controls = new LinearLayout(c);
        controls.setOrientation(compact ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        if (!compact) controls.setGravity(Gravity.CENTER_VERTICAL);
        pad(controls, portrait ? 10 : 12, compact ? 6 : shortHeight ? 5 : 8);
        tabs = new LinearLayout(c);
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        if (portrait || compact) {
            controls.addView(portrait ? tabs : LauncherLayout.scrollWrap(c, tabs),
                new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
        } else {
            controls.addView(tabs);
            controls.addView(LauncherUi.hGap(c, 8));
        }

        LinearLayout input = search(c, pal, "筛选已启用 / ID / #序号…", query, onSearch);
        LinearLayout.LayoutParams lp = compact ? new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
            : new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f);
        if (compact) lp.topMargin = dp(c, 6);
        controls.addView(input, lp);
    }

    void bind(LauncherUi.Palette pal, LauncherBackend.LoadOrderDiag diag, String mode) {
        int count = diag == null ? 0 : diag.errorCount + diag.warnCount;
        if (pal == lastPalette && count == lastCount && mode.equals(lastMode)) return;
        lastPalette = pal;
        lastCount = count;
        lastMode = mode;
        tabs.removeAllViews();
        tabs.addView(LauncherUi.segmentedControl(tabs.getContext(), pal,
            new String[] { "全部", issueLabel(count), "含DLL" },
            new String[] { "all", "issues", "dll" }, mode, portrait, onMode));
    }

    static String issueLabel(int count) {
        return count > 0 ? "异常 (" + count + ")" : "异常";
    }

    static String queryText(CharSequence text) {
        return text == null ? "" : text.toString().trim();
    }

    private static LinearLayout search(Context c, LauncherUi.Palette pal, String hint,
                                       String initial, Consumer<String> onSearch) {
        LinearLayout row = LauncherUi.row(c);
        EditText input = LauncherUi.input(c, pal, hint, initial, false);
        input.setTextSize(13f);
        pad(input, 12, 7.5f);
        row.addView(input, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f));

        // Clearing is an ordinary edit. Only the watcher below dispatches the new query.
        TextView clear = LauncherUi.neutralButton(c, pal, "清空", v -> input.setText(""));
        pad(clear, 11, 7);
        clear.setTextSize(12f);
        clear.setVisibility(initial.isEmpty() ? View.GONE : View.VISIBLE);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT);
        lp.leftMargin = dp(c, 6);
        row.addView(clear, lp);
        input.addTextChangedListener(new TextWatcher() {
            private String previous = initial;
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable text) {
                String query = queryText(text);
                if (previous.equals(query)) return;
                previous = query;
                clear.setVisibility(query.isEmpty() ? View.GONE : View.VISIBLE);
                onSearch.accept(query);
            }
        });
        return row;
    }

    private static void pad(View view, float horizontal, float vertical) {
        int x = dp(view.getContext(), horizontal);
        int y = dp(view.getContext(), vertical);
        view.setPadding(x, y, x, y);
    }
}
