package com.local.waylith.port;

import java.text.DateFormat;
import java.util.Date;
import java.util.List;

import com.local.waylith.port.LauncherBackend.DashboardStats;
import com.local.waylith.port.LauncherBackend.DuplicateCopy;
import com.local.waylith.port.LauncherBackend.DuplicateGroup;
import com.local.waylith.port.LauncherBackend.ModpackInfo;

import static com.local.waylith.port.LauncherBackend.formatBytes;

/** Text and counts for the mod tools. No scans, file operations or changes to the user's selection. */
final class ModToolsPresentation {
    private ModToolsPresentation() {}

    static String counts(int enabled, int installed) {
        return "已启用 " + enabled + " 个" + (installed < 0 ? "" : " · 本地 " + installed);
    }

    static String packInfo(ModpackInfo pack, DateFormat dates) {
        return pack.modCount + " 个模组 · " + dates.format(new Date(pack.lastModified))
                + (pack.isRml ? " · 游戏 ModLists" : "");
    }

    static String prepStatus(String last, DashboardStats stats) {
        if (!last.isEmpty()) return last;
        return "本地 " + stats.installedModCount + " 个 · 已启用 " + stats.activeModCount
                + " · 着色器 " + formatBytes(stats.shaderCacheBytes + stats.vkPipelineBytes);
    }

    static String tpsAction(String bundled, String installed) {
        if (bundled.equals(installed)) return "重装";
        return "未安装".equals(installed) || "未识别".equals(installed) ? "安装" : "更新";
    }

    static String rulesInfo(RimArchoRules.RulesBundle rules) {
        return "社区规则 " + rules.communityPkgCount + " 项 · 日志语料库 "
                + (rules.observedHarmlessCount + rules.observedHarmfulCount) + " 条"
                + (rules.communityFromUserCache ? "（已联网更新）" : "（内置最新）");
    }

    static String copyInfo(DuplicateCopy copy, DateFormat dates) {
        return formatBytes(copy.sizeBytes) + " · " + dates.format(new Date(copy.lastModified))
                + (copy.has17 ? " · 1.7" : " · 旧版");
    }

    // The preview is capped, but its cleanup confirmation covers every group.
    static final class DuplicateSummary {
        final int visibleGroups;
        final int redundantCount;
        final long redundantBytes;

        DuplicateSummary(List<DuplicateGroup> groups) {
            visibleGroups = Math.min(25, groups.size());
            int count = 0;
            long bytes = 0L;
            for (DuplicateGroup group : groups) {
                for (DuplicateCopy copy : group.copies) {
                    if (copy.keepRecommended) continue;
                    count++;
                    bytes += copy.sizeBytes;
                }
            }
            redundantCount = count;
            redundantBytes = bytes;
        }
    }
}
