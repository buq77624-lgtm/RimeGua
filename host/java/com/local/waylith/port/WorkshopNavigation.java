package com.local.waylith.port;

import android.content.Context;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.EnumMap;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import com.local.waylith.port.WorkshopQueuePresentation.Counts;
import com.local.waylith.port.WorkshopQueuePresentation.Filter;

/** Tab keys are also used by navigation history. Sources opens a separate activity. */
final class WorkshopNavigation {
    enum Pane {
        DISCOVER("discover", "发现"),
        SUBSCRIPTIONS("subscriptions", "订阅"),
        QUEUE("queue", "下载"),
        UPDATES("updates", "更新"),
        ACCOUNT("account", "账号");

        final String key, title;

        Pane(String key, String title) {
            this.key = key;
            this.title = title;
        }

        String label(Counts counts, boolean running, String session) {
            if (this == ACCOUNT) {
                if ("Online".equals(session)) return "账号 ●";
                if ("NeedCode".equals(session)) return "验证";
            }
            if (!running) return title;
            int count = this == QUEUE ? counts.get(Filter.ACTIVE) : this == UPDATES ? counts.outdated : 0;
            return count > 0 ? title + " " + Math.min(count, 99) : title;
        }
    }

    private static final Pane[] PANES = Pane.values();
    private final EnumMap<Pane, TextView> tabs = new EnumMap<>(Pane.class);
    private final BiConsumer<TextView, Boolean> style;
    private String lastPane;
    private LauncherUi.Palette lastPalette;
    final LinearLayout row;

    WorkshopNavigation(Context context, LauncherUi.Palette pal, boolean shortHeight,
                       Consumer<String> openPane, Runnable openSources, BiConsumer<TextView, Boolean> style) {
        this.style = style;
        row = LauncherUi.row(context);
        int height = LauncherUi.dp(context, shortHeight ? 32 : 39);
        for (Pane pane : PANES) {
            TextView tab = LauncherUi.text(context, pane.title, 12.5f, pal.secondary, true);
            tab.setGravity(Gravity.CENTER);
            tab.setSingleLine(true);
            tab.setOnClickListener(v -> openPane.accept(pane.key));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, height, 1f);
            if (!tabs.isEmpty()) lp.leftMargin = LauncherUi.dp(context, 4);
            row.addView(tab, lp);
            tabs.put(pane, tab);
        }
        TextView sources = LauncherUi.text(context, "模组源", 12f, pal.accent, true);
        sources.setGravity(Gravity.CENTER);
        sources.setSingleLine(true);
        sources.setOnClickListener(v -> openSources.run());
        row.addView(sources, new LinearLayout.LayoutParams(0, height, 1.2f));
    }

    void bind(LauncherUi.Palette palette, String active, Counts counts, boolean running, String session) {
        for (Pane pane : PANES) {
            TextView tab = tabs.get(pane);
            boolean selected = pane.key.equals(active);
            if (lastPalette != palette || selected != pane.key.equals(lastPane)) {
                style.accept(tab, selected);
            }
            String label = pane.label(counts, running, session);
            if (!label.contentEquals(tab.getText())) tab.setText(label);
        }
        lastPane = active;
        lastPalette = palette;
    }
}
