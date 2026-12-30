package com.local.waylith.port;

import android.content.Context;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.function.BooleanSupplier;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

/** Builds one workshop layout. Service state and all commands stay in the host. */
final class WorkshopWorkspace {
    private final Context context;
    private final LauncherUi.Palette pal;
    private final boolean phone;
    private final boolean portrait;

    WorkshopWorkspace(Context context, LauncherUi.Palette pal, boolean phone, boolean portrait) {
        this.context = context;
        this.pal = pal;
        this.phone = phone;
        this.portrait = portrait;
    }

    private int dp(float value) {
        return LauncherUi.dp(context, value);
    }

    private LinearLayout column() {
        LinearLayout col = new LinearLayout(context);
        col.setOrientation(LinearLayout.VERTICAL);
        return col;
    }

    private static LinearLayout.LayoutParams fill() {
        return new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
    }

    private static LinearLayout.LayoutParams weighted(float weight) {
        return new LinearLayout.LayoutParams(0, WRAP_CONTENT, weight);
    }

    static final class Panes {
        final LinearLayout row;
        final TextView queue, account;

        Panes(LinearLayout row, TextView queue, TextView account) {
            this.row = row;
            this.queue = queue;
            this.account = account;
        }
    }

    private TextView tab(String name, int color, int y, View.OnClickListener action) {
        TextView item = LauncherUi.text(context, name, 12.5f, color, true);
        item.setGravity(Gravity.CENTER);
        item.setPadding(dp(10), y, dp(10), y);
        item.setClickable(true);
        item.setOnClickListener(action);
        return item;
    }

    Panes addPaneSwitch(LinearLayout parent, boolean landscape, View.OnClickListener showQueue,
                        View.OnClickListener showAccount) {
        LinearLayout row = LauncherUi.row(context);
        int y = dp(landscape ? 6 : 8);
        TextView queue = tab("工坊队列 (0)", pal.primaryInk, y, showQueue);
        TextView account = tab("账号与连接", pal.secondary, y, showAccount);
        LinearLayout.LayoutParams first = weighted(1f);
        first.rightMargin = dp(8);
        row.addView(queue, first);
        row.addView(account, weighted(1f));
        LinearLayout.LayoutParams lp = fill();
        lp.bottomMargin = dp(landscape ? 5 : 8);
        parent.addView(row, lp);
        return new Panes(row, queue, account);
    }

    interface Header {
        View create(String kicker, String title, View badge);
    }

    static final class Section {
        final LinearLayout card, body;
        final TextView badge;

        Section(LinearLayout card, LinearLayout body, TextView badge) {
            this.card = card;
            this.body = body;
            this.badge = badge;
        }
    }

    private Section addSection(LinearLayout parent, Header header, String kicker, String title,
                               String status, int top) {
        LinearLayout card = LauncherUi.groupCard(context, pal);
        TextView badge = LauncherUi.tag(context, status, pal.inputBg, pal.secondary);
        card.addView(header.create(kicker, title, badge));
        card.addView(LauncherUi.fullDivider(context, pal));
        LinearLayout body = column();
        body.setPadding(dp(16), dp(top), dp(16), dp(14));
        card.addView(body);
        parent.addView(card);
        parent.addView(LauncherUi.vGap(context, 12));
        return new Section(card, body, badge);
    }

    static final class Connection {
        final ScrollView scroll;
        final Section auth, network;

        Connection(ScrollView scroll, Section auth, Section network) {
            this.scroll = scroll;
            this.auth = auth;
            this.network = network;
        }
    }

    Connection connection(Header header) {
        ScrollView scroll = new ScrollView(context);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setFillViewport(true);
        LinearLayout col = column();
        Section auth = addSection(col, header, "01 // STEAM WORKSHOP SERVICE", "创意工坊服务", "未启动", 14);
        Section network = addSection(col, header, "02 // STEAM CONNECTION", "连接与加速", "待连接", 12);
        scroll.addView(col, new ViewGroup.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
        return new Connection(scroll, auth, network);
    }

    static final class Queue {
        final LinearLayout card, tools, content;
        final TextView title, busy;

        Queue(LinearLayout card, LinearLayout tools, LinearLayout content, TextView title, TextView busy) {
            this.card = card;
            this.tools = tools;
            this.content = content;
            this.title = title;
            this.busy = busy;
        }
    }

    private static String toolsLabel(boolean shown) {
        return shown ? "收起工具 ▴" : "链接/工具 ▾";
    }

    Queue queue(boolean shortHeight, boolean shown, BooleanSupplier toggleTools) {
        boolean small = shortHeight || portrait;
        LinearLayout card = LauncherUi.groupCard(context, pal);
        TextView busy = LauncherUi.tag(context, "处理中…", pal.greenTint, pal.green);
        busy.setVisibility(View.GONE);
        LinearLayout head = LauncherUi.row(context);
        head.setPadding(dp(small ? 14 : 18), dp(shortHeight ? 6 : portrait ? 9 : 12),
                dp(small ? 12 : 16), dp(shortHeight ? 6 : portrait ? 7 : 8));
        LinearLayout labels = column();
        if (!shortHeight) labels.addView(LauncherUi.kicker(context, pal, "03 // DOWNLOAD QUEUE"));
        TextView title = LauncherUi.text(context, "工坊队列 (0)", small ? 15f : 16.5f, pal.label, true);
        if (!shortHeight) title.setPadding(0, dp(2), 0, 0);
        labels.addView(title);
        head.addView(labels, weighted(1f));
        head.addView(busy);
        LinearLayout tools = column();
        if (phone || shortHeight) {
            TextView toggle = LauncherUi.neutralButton(context, pal, toolsLabel(shown), null);
            toggle.setTextSize(11.5f);
            toggle.setPadding(dp(9), dp(4.5f), dp(9), dp(4.5f));
            toggle.setOnClickListener(v -> {
                boolean expanded = toggleTools.getAsBoolean();
                tools.setVisibility(expanded ? View.VISIBLE : View.GONE);
                toggle.setText(toolsLabel(expanded));
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT);
            lp.leftMargin = dp(6);
            head.addView(toggle, lp);
        }
        card.addView(head);
        card.addView(LauncherUi.fullDivider(context, pal));
        LinearLayout content = column();
        int side = dp(small ? 10 : 14);
        content.setPadding(side, dp(shortHeight ? 6 : portrait ? 8 : 10),
                side, dp(shortHeight ? 5 : portrait ? 7 : 8));
        return new Queue(card, tools, content, title, busy);
    }

    private void size(TextView button, float font, float x, float y) {
        button.setTextSize(font);
        button.setPadding(dp(x), dp(y), dp(x), dp(y));
    }

    void addLinks(Queue queue, boolean shortHeight, EditText links, TextView paste, TextView parse) {
        LinearLayout row = LauncherUi.row(context);
        if (portrait) {
            links.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 13f);
            links.setPadding(dp(12), dp(8), dp(12), dp(8));
            queue.tools.addView(links, fill());
            size(paste, 12.5f, 10, 7.5f);
            size(parse, 12.5f, 12, 7.5f);
            row.addView(paste, weighted(0.7f));
            row.addView(LauncherUi.hGap(context, 8));
            row.addView(parse, weighted(1.3f));
            LinearLayout.LayoutParams params = fill();
            params.topMargin = dp(7);
            queue.tools.addView(row, params);
        } else {
            row.addView(links, weighted(1f));
            row.addView(LauncherUi.hGap(context, 6));
            row.addView(paste);
            row.addView(LauncherUi.hGap(context, 6));
            row.addView(parse);
            queue.tools.addView(row);
        }
        queue.tools.addView(LauncherUi.vGap(context, shortHeight || portrait ? 6 : 8));
    }

    void addActions(Queue queue, boolean shortHeight, boolean shown, TextView... buttons) {
        LinearLayout row = LauncherUi.row(context);
        for (TextView button : buttons) {
            if (phone) size(button, 12f, 10, 6.5f);
            if (row.getChildCount() > 0) row.addView(LauncherUi.hGap(context, 6));
            row.addView(button);
        }
        queue.tools.addView(LauncherLayout.scrollWrap(context, row));
        queue.tools.addView(LauncherUi.vGap(context, shortHeight || portrait ? 6 : 8));
        queue.tools.setVisibility(shown ? View.VISIBLE : View.GONE);
        queue.content.addView(queue.tools);
    }

    EditText searchField(String query, boolean shortHeight) {
        EditText input = LauncherUi.input(context, pal, "搜索队列模组名 / ID / 标签…", query, false);
        input.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 12.5f);
        int y = dp(shortHeight ? 4.5f : 6);
        input.setPadding(dp(10), y, dp(10), y);
        return input;
    }

    LinearLayout addSearch(Queue queue, boolean shortHeight, EditText search, View.OnClickListener clear) {
        LinearLayout row = LauncherUi.row(context);
        row.addView(search, weighted(1f));
        row.addView(LauncherUi.hGap(context, 6));
        row.addView(LauncherUi.neutralButton(context, pal, "清空", clear));
        queue.content.addView(row);
        queue.content.addView(LauncherUi.vGap(context, shortHeight ? 4 : 6));

        HorizontalScrollView scroll = new HorizontalScrollView(context);
        scroll.setHorizontalScrollBarEnabled(false);
        LinearLayout chips = LauncherUi.row(context);
        scroll.addView(chips, new ViewGroup.LayoutParams(WRAP_CONTENT, WRAP_CONTENT));
        queue.content.addView(scroll, fill());
        return chips;
    }

    static final class Status {
        final LinearLayout box;
        final TextView text;
        final ProgressBar progress;

        Status(LinearLayout box, TextView text, ProgressBar progress) {
            this.box = box;
            this.text = text;
            this.progress = progress;
        }
    }

    Status addStatus(Queue queue) {
        LinearLayout box = column();
        box.setPadding(0, dp(7), 0, dp(2));
        TextView text = LauncherUi.text(context, "", 12f, pal.accent, true);
        text.setSingleLine(true);
        text.setEllipsize(TextUtils.TruncateAt.END);
        box.addView(text);
        ProgressBar progress = LauncherUi.appleProgressBar(context, pal);
        box.addView(progress, new LinearLayout.LayoutParams(MATCH_PARENT, dp(4)));
        box.setVisibility(View.GONE);
        queue.content.addView(box);
        queue.card.addView(queue.content);
        queue.card.addView(LauncherUi.fullDivider(context, pal));
        return new Status(box, text, progress);
    }

    TextView addList(Queue queue, ListView list) {
        FrameLayout host = new FrameLayout(context);
        host.addView(list, new FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT));
        TextView empty = LauncherUi.text(context,
                "当前筛选下暂无模组。\n登录后可读取全部 Steam 订阅、粘贴工坊/合集链接或检查更新。",
                12.5f, pal.secondary, false);
        empty.setGravity(Gravity.CENTER);
        empty.setLineSpacing(dp(4), 1f);
        empty.setPadding(dp(24), dp(28), dp(24), dp(28));
        host.addView(empty, new FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT));
        queue.card.addView(host, new LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f));
        return empty;
    }
}
