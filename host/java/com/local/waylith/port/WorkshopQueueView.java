package com.local.waylith.port;

import android.content.Context;
import android.view.View;
import android.widget.BaseAdapter;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import java.util.EnumMap;
import java.util.function.Consumer;
import com.local.waylith.port.LauncherUi.Palette;
import com.local.waylith.port.WorkshopQueuePresentation.Counts;
import com.local.waylith.port.WorkshopQueuePresentation.Filter;

/** References for one queue page. Progress updates leave search focus and filter views intact. */
final class WorkshopQueueView {
    private static final Filter[] FILTERS = Filter.values();
    private final WorkshopWorkspace.Queue queue;
    private final WorkshopWorkspace.Status status;
    private final TextView download, cancel, empty;
    private final ListView list;
    private final LinearLayout filters;
    private final Consumer<String> select;
    private final EnumMap<Filter, TextView> chips = new EnumMap<>(Filter.class);
    private Palette lastPalette;
    private boolean lastPhone;
    private String lastMode;
    private Counts lastCounts;

    WorkshopQueueView(WorkshopWorkspace workspace, WorkshopWorkspace.Queue queue,
                      TextView download, TextView cancel, LinearLayout filters,
                      BaseAdapter adapter, Consumer<String> select) {
        this.queue = queue;
        this.download = download;
        this.cancel = cancel;
        this.filters = filters;
        this.select = select;
        status = workspace.addStatus(queue);
        list = workspace.queueList();
        list.setAdapter(adapter);
        empty = workspace.addList(queue, list);
    }

    private static void text(TextView label, String value) {
        if (!value.contentEquals(label.getText())) label.setText(value);
    }

    void show(boolean visible) {
        queue.card.setVisibility(visible ? View.VISIBLE : View.GONE);
    }

    void showEmpty(boolean isEmpty) {
        empty.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
        list.setVisibility(isEmpty ? View.GONE : View.VISIBLE);
    }

    void bind(WorkshopQueuePresentation model) {
        text(queue.title, model.title);
        text(download, model.download);
        cancel.setVisibility(model.running ? View.VISIBLE : View.GONE);
        if (model.running) text(queue.busy, model.busyLabel);
        queue.busy.setVisibility(model.running ? View.VISIBLE : View.GONE);
        boolean visible = !model.status.isEmpty();
        status.box.setVisibility(visible ? View.VISIBLE : View.GONE);
        if (visible) {
            text(status.text, model.status);
            status.progress.setVisibility(model.running ? View.VISIBLE : View.GONE);
            if (model.running) status.progress.setProgress(model.progress);
        }
    }

    void bindFilters(Palette pal, boolean phone, String current, Counts counts) {
        Context context = filters.getContext();
        boolean rebuild = lastCounts == null || lastPhone != phone || lastPalette != pal;
        if (rebuild) {
            filters.removeAllViews();
            chips.clear();
        }
        for (Filter filter : FILTERS) {
            boolean on = filter.key.equals(current);
            TextView chip = chips.get(filter);
            if (rebuild) {
                if (!chips.isEmpty()) filters.addView(LauncherUi.hGap(context, phone ? 4 : 6));
                chip = LauncherUi.text(context, counts.label(filter, phone), phone ? 11f : 11.5f,
                        on ? 0xFFFFFFFF : pal.secondary, true);
                int x = LauncherUi.dp(context, phone ? 8 : 10);
                int y = LauncherUi.dp(context, phone ? 4.5f : 5);
                chip.setPadding(x, y, x, y);
                chip.setClickable(true);
                chip.setFocusable(true);
                chip.setOnClickListener(v -> select.accept(filter.key));
                filters.addView(chip);
                chips.put(filter, chip);
            } else if (lastCounts.get(filter) != counts.get(filter)) {
                chip.setText(counts.label(filter, phone));
            }
            if (rebuild || on != filter.key.equals(lastMode)) {
                if (!rebuild) chip.setTextColor(on ? 0xFFFFFFFF : pal.secondary);
                chip.setBackground(LauncherUi.roundRect(context, on ? pal.accent : pal.inputBg,
                        on ? 0 : pal.cardBorder, 99f));
            }
        }
        lastCounts = counts;
        lastMode = current;
        lastPhone = phone;
        lastPalette = pal;
    }
}
