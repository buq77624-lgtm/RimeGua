package com.local.waylith.port;

import android.content.Context;
import android.graphics.drawable.ColorDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;
import static com.local.waylith.port.LauncherUi.dp;

/** Shared list chrome and feedback. Draft changes stay in the workspace. */
final class ModListPane {
    private ModListPane() {}

    static DragReorderListView list(Context c, LauncherUi.Palette pal, boolean active,
                                    DragReorderListView.SwipeSelectListener listener) {
        DragReorderListView list = new DragReorderListView(c);
        list.setDivider(new ColorDrawable(pal.separator));
        list.setDividerHeight(LauncherUi.px1(c));
        list.setCacheColorHint(0);
        list.setSelector(new ColorDrawable(0x00000000));
        list.setVerticalScrollBarEnabled(true);
        list.setFastScrollEnabled(false);
        list.setClipToPadding(false);
        list.setPadding(0, 0, 0, dp(c, 8));
        if (active) {
            list.setPaletteColors(pal.accent, pal.dark ? 0xEE2A2823 : 0xEE1F1D19,
                0xFFFFFFFF, pal.card, pal.accent);
        } else {
            list.setDragEnabled(false);
        }
        list.setSwipeSelectListener(listener);
        return list;
    }

    static TextView attach(LinearLayout parent, DragReorderListView list, LauncherUi.Palette pal) {
        Context c = parent.getContext();
        FrameLayout wrapper = new FrameLayout(c);
        wrapper.addView(list, new FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT));
        TextView empty = LauncherUi.text(c, "", 13f, pal.secondary, false);
        empty.setGravity(Gravity.CENTER);
        int x = dp(c, 20), y = dp(c, 24);
        empty.setPadding(x, y, x, y);
        empty.setVisibility(View.GONE);
        wrapper.addView(empty, new FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.CENTER));
        parent.addView(wrapper, new LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f));
        return empty;
    }

    static void showEmpty(TextView view, String message) {
        if (view == null) return;
        if (message != null) view.setText(message);
        view.setVisibility(message == null ? View.GONE : View.VISIBLE);
    }

    static String inactiveMessage(boolean empty, boolean indexed, String query) {
        if (!empty) return null;
        if (!indexed) return "正在构建本地模组索引…\n首次升级扫描完成后将缓存瞬开";
        return query.isEmpty() ? "所有本地模组均已启用" : "无匹配的未启用模组\n清空搜索可查看全部";
    }

    static String activeMessage(boolean empty, boolean indexed, String mode, String query) {
        if (!empty) return null;
        if (!indexed && !"all".equals(mode)) return "正在构建本地模组索引…";
        if ("issues".equals(mode)) {
            return query.isEmpty() ? "未检测到任何异常或冲突模组" : "没有匹配的异常模组\n清空搜索可查看全部异常";
        }
        return "没有匹配的已启用模组\n可切换筛选或从左侧启用";
    }

    static String dragLabel(ModLists lists, List<String> draft, int fromPos, int insertGap) {
        List<Integer> slots = lists.activeSlots;
        int total = slots.size();
        if (draft == null || fromPos < 0 || fromPos >= total) return "";
        int gap = Math.max(0, Math.min(total, insertGap));
        int dest = gap > fromPos ? gap - 1 : gap;
        String from = "#" + (slots.get(fromPos) + 1);
        if (dest == fromPos) return from + " · 保持当前位置";
        String arrow = from + " → #" + (slots.get(dest) + 1);
        if (gap == total) return arrow + " · 放到列表末尾";
        int target = slots.get(gap);
        if (target < 0 || target >= draft.size()) return "";
        String id = draft.get(target);
        LauncherBackend.ModInspectItem item = lists.byId.get(LauncherBackend.normalizePkgId(id));
        String name = item == null || item.name == null || item.name.isEmpty() ? id : item.name;
        if (name == null) return "";
        if (name.codePointCount(0, name.length()) > 16) name = name.substring(0, name.offsetByCodePoints(0, 15)) + "…";
        return arrow + " · 放到「" + name + "」上方";
    }
}
