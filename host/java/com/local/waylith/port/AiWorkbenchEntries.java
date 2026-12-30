package com.local.waylith.port;

import java.util.List;
import com.local.waylith.port.LauncherBackend.EditableTranslationItem;

/** Result card for one render. The host owns the search and the items supplied to the editor. */
final class AiWorkbenchEntries {
    enum State { LOADING, ERROR, EMPTY, RESULTS }

    final State state;
    final String title, message, detail;
    final boolean offerBuiltIn;
    final int visible;
    private final List<EditableTranslationItem> items;

    AiWorkbenchEntries(List<EditableTranslationItem> items, int limit, boolean loading,
                       String progress, String error, boolean unfiltered, boolean canIncludeBuiltIn) {
        this.items = items;
        int size = items.size();
        title = loading ? "正在检索…" : "匹配词条（" + size + (size >= limit ? "+" : "") + "）";
        if (loading) {
            state = State.LOADING;
            message = "正在检索汉化 XML 词条…";
            detail = progress != null && !progress.isEmpty()
                    ? progress : "首次扫描会索引启用模组的语言与 Defs 文件，模组多时需要一点时间";
        } else if (error != null && !error.isEmpty()) {
            state = State.ERROR;
            message = "检索失败";
            detail = error;
        } else if (items.isEmpty()) {
            state = State.EMPTY;
            message = unfiltered ? "暂未检测到 Port17_AI_*.xml 译文" : "当前条件下未找到匹配词条";
            detail = canIncludeBuiltIn
                    ? "该模组主要含内置中文，可切到「含内置中文」查看全部条目，或新增手动词条。"
                    : "请先在「智能汉化」页执行一次模组补全，或换一个模组 / 关键词重试。";
        } else {
            state = State.RESULTS;
            message = size > limit ? "已显示 " + limit + " / " + size + " 条" : "";
            detail = "可继续加载，或用关键词 / 选定单个模组缩小范围";
        }
        offerBuiltIn = state == State.EMPTY && canIncludeBuiltIn;
        visible = state == State.RESULTS ? Math.min(size, limit) : 0;
    }

    boolean hasMore() { return state == State.RESULTS && items.size() > visible; }

    EditableTranslationItem itemAt(int index) { return items.get(index); }
}
