package com.local.waylith.port;

import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

/** Both panes reuse holders, but the enabled list is indexed by filtered draft slots. */
final class ModRowAdapter<R extends ModRows.Row> extends BaseAdapter {
    interface Bind<R> { void row(R holder, int position); }

    private final List<?> items;
    private final Class<R> holderType;
    private final Function<BaseAdapter,R> create;
    private final Bind<R> bind;
    private final Consumer<ModRows.Row> thumbnail;

    ModRowAdapter(List<?> items, Class<R> holderType, Function<BaseAdapter,R> create,
                  Bind<R> bind, Consumer<ModRows.Row> thumbnail) {
        this.items = items;
        this.holderType = holderType;
        this.create = create;
        this.bind = bind;
        this.thumbnail = thumbnail;
    }

    @Override public int getCount() { return items.size(); }
    @Override public Object getItem(int position) { return items.get(position); }
    @Override public long getItemId(int position) { return position; }

    @Override public View getView(int position, View recycled, ViewGroup parent) {
        R holder;
        if (recycled == null || !holderType.isInstance(recycled.getTag())) {
            holder = create.apply(this);
            holder.row.setTag(holder);
        } else {
            holder = holderType.cast(recycled.getTag());
        }
        bind.row(holder, position);
        thumbnail.accept(holder);
        return holder.row;
    }
}
