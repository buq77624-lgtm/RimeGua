package com.local.waylith.port;

import java.util.List;
import com.local.waylith.port.LauncherBackend.ModMeta;

/** Read-only projection of the current workbench filter and index. */
final class AiWorkbenchScope {
    final boolean selected;
    final String label;
    final boolean aiOnly;

    AiWorkbenchScope(List<ModMeta> mods, String id, boolean aiOnly) {
        this.aiOnly = aiOnly;
        for (int i = 0; i < mods.size(); i++) {
            ModMeta mod = mods.get(i);
            if (mod.packageId != null && mod.packageId.equalsIgnoreCase(id)) {
                selected = true;
                label = mod.name;
                return;
            }
        }
        selected = false;
        label = "跨模组检索（全部 Port17_AI_*.xml · 可选定单模组共 " + mods.size() + " 个）";
    }

    String sourceLabel() {
        return aiOnly ? "当前仅看启动器 AI / 手动补充词条" : "当前包含模组自带内置中文 + AI 词条（可覆写任意条）";
    }

    static String glossaryHint(int size) {
        return "词汇规范：" + (size == 0 ? "暂未设置术语，建议加入固定专有名词"
                : "已启用 " + size + " 条术语词典（自动注入后续 AI 翻译与重译提示词）");
    }
}
