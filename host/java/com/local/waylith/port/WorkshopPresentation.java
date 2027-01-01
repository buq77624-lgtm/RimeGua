package com.local.waylith.port;

import java.util.Map;

/** Read-only queue calculations and metadata fallbacks shared by the header, list and detail view. */
final class WorkshopPresentation {
    private final Map<String, LauncherBackend.WorkshopPublicMeta> wsHydratedMeta;

    WorkshopPresentation(Map<String, LauncherBackend.WorkshopPublicMeta> metadata) {
        wsHydratedMeta = metadata;
    }

    static int overallPercent(LauncherBackend.WorkshopStateSnapshot snap)
    {
        if (snap == null || snap.items.isEmpty()) return -1;
        if (snap.queueTotal > 0)
        {
            float activeFrac = 0f;
            for (LauncherBackend.WorkshopItemInfo it : snap.items)
            {
                if ((!snap.activeItemId.isEmpty() && snap.activeItemId.equals(it.id))
                    || (snap.activeItemId.isEmpty() && ("Downloading".equals(it.state) || "Installing".equals(it.state))))
                {
                    activeFrac = Math.max(0f, Math.min(1f, it.progress));
                    break;
                }
            }
            float pct = ((snap.queueDone + activeFrac) * 100f) / (float) snap.queueTotal;
            return Math.max(1, Math.min(99, Math.round(pct)));
        }
        int count = 0;
        float sum = 0f;
        for (LauncherBackend.WorkshopItemInfo it : snap.items)
        {
            if ("Done".equals(it.state)) { count++; sum += 100f; }
            else if ("Downloading".equals(it.state) || "Installing".equals(it.state))
            {
                count++;
                sum += Math.max(0f, Math.min(100f, it.progress * 100f));
            }
            else if ("Queued".equals(it.state))
            {
                count++;
            }
        }
        if (count == 0) return -1;
        return Math.max(1, Math.min(99, Math.round(sum / count)));
    }

    static long activeSpeed(LauncherBackend.WorkshopStateSnapshot snap)
    {
        if (snap == null || snap.items.isEmpty()) return 0L;
        for (LauncherBackend.WorkshopItemInfo it : snap.items)
        {
            if ((!snap.activeItemId.isEmpty() && snap.activeItemId.equals(it.id)) || "Downloading".equals(it.state))
            {
                if (it.speedBytesPerSec > 0L) return it.speedBytesPerSec;
            }
        }
        return 0L;
    }

    static String networkLabel(String mode)
    {
        if ("off".equals(mode)) return "直连（不加速）";
        if ("ws".equals(mode)) return "仅 WS-443";
        if ("all".equals(mode)) return "WS + TCP";
        return "WS-443 优先";
    }

    static String cellLabel(int cellId)
    {
        switch (cellId)
        {
            case 0:   return "自动最近";
            case 140: return "上海";
            case 141: return "北京";
            case 142: return "广州";
            case 46:  return "香港";
            case 32:  return "东京";
            case 29:  return "新加坡";
            case 62:  return "洛杉矶";
            default:  return "区域 #" + cellId;
        }
    }

    String title(LauncherBackend.WorkshopItemInfo it)
    {
        LauncherBackend.WorkshopPublicMeta pub = wsHydratedMeta.get(it.id);
        if (it.title != null && !it.title.isEmpty() && !it.title.equals(it.id)) return it.title;
        if (pub != null && !pub.title.isEmpty()) return pub.title;
        return it.id;
    }

    String previewUrl(LauncherBackend.WorkshopItemInfo it)
    {
        if (it.previewUrl != null && !it.previewUrl.isEmpty()) return it.previewUrl;
        LauncherBackend.WorkshopPublicMeta pub = wsHydratedMeta.get(it.id);
        return pub != null ? pub.previewUrl : "";
    }

    String tags(LauncherBackend.WorkshopItemInfo it)
    {
        if (it.tags != null && !it.tags.isEmpty()) return it.tags;
        LauncherBackend.WorkshopPublicMeta pub = wsHydratedMeta.get(it.id);
        return pub != null ? pub.tags : "";
    }

    String summary(LauncherBackend.WorkshopItemInfo it)
    {
        if (it.summary != null && !it.summary.isEmpty()) return it.summary;
        LauncherBackend.WorkshopPublicMeta pub = wsHydratedMeta.get(it.id);
        return pub != null ? pub.summary : "";
    }

    long size(LauncherBackend.WorkshopItemInfo it)
    {
        if (it.sizeBytes > 0L) return it.sizeBytes;
        LauncherBackend.WorkshopPublicMeta pub = wsHydratedMeta.get(it.id);
        return pub != null ? pub.sizeBytes : 0L;
    }

    long updated(LauncherBackend.WorkshopItemInfo it)
    {
        if (it.updatedSec > 0L) return it.updatedSec;
        LauncherBackend.WorkshopPublicMeta pub = wsHydratedMeta.get(it.id);
        return pub != null ? pub.updatedSec : 0L;
    }

    long subscriptions(LauncherBackend.WorkshopItemInfo it)
    {
        if (it.subscriptions > 0L) return it.subscriptions;
        LauncherBackend.WorkshopPublicMeta pub = wsHydratedMeta.get(it.id);
        return pub != null ? pub.subscriptions : 0L;
    }

    private static boolean isNumericVersionTag(String tag)
    {
        if (tag == null) return false;
        String s = tag.trim();
        int dot = s.indexOf('.');
        if (dot <= 0 || dot >= s.length() - 1) return false;
        for (int i = 0; i < s.length(); i++)
        {
            char c = s.charAt(i);
            if (i != dot && (c < '0' || c > '9')) return false;
        }
        return true;
    }

    static String versionTag(String tagsCsv)
    {
        if (tagsCsv == null || tagsCsv.isEmpty()) return "";
        String[] parts = tagsCsv.split(",");
        boolean hasVer = false;
        for (String p : parts)
        {
            String t = p.trim();
            if ("1.7".equals(t)) return "1.7";
            if (isNumericVersionTag(t)) hasVer = true;
        }
        return hasVer ? "old" : "";
    }

    static String stateLabel(LauncherBackend.WorkshopItemInfo it)
    {
        if ("Unknown".equals(it.state)) return "待安装";
        if ("Installed".equals(it.state)) return "已最新";
        if ("Outdated".equals(it.state)) return "有更新";
        if ("Untracked".equals(it.state)) return "未知版";
        if ("Queued".equals(it.state)) return "排队中";
        if ("Downloading".equals(it.state)) return Math.round(it.progress * 100f) + "%";
        if ("Installing".equals(it.state)) return "预编译装";
        if ("Done".equals(it.state)) return "已装好";
        if ("Failed".equals(it.state)) return "失败";
        return it.state;
    }

    static String fingerprint(boolean running, LauncherBackend.WorkshopStateSnapshot s)
    {
        if (s == null || !s.valid) return running + "|invalid";
        StringBuilder sb = new StringBuilder();
        sb.append(running).append('|').append(s.sessionState).append('|').append(s.account)
          .append('|').append(s.personal).append('|').append(s.cloudBusy).append('|').append(s.guestOnline).append('|').append(s.cooldown)
          .append('|').append(s.message).append('|').append(s.codePrompt).append('|').append(s.guardChallenge)
          .append('|').append(s.qrUrl).append('|').append(s.busy).append('|').append(s.status)
          .append('|').append(s.connectPhase).append('|').append(s.connectedHost)
          .append('|').append(s.connectedPingMs).append('|').append(s.cdnHost)
          .append('|').append(s.netMode).append('|').append(s.cellId).append('|').append(s.concurrency)
          .append('|').append(s.queueDone).append('|').append(s.queueTotal).append('|').append(s.activeItemId)
          .append('|').append(s.items.size());
        for (LauncherBackend.WorkshopItemInfo it : s.items)
        {
            sb.append(';').append(it.id).append(':').append(it.state).append(':').append(it.selected)
              .append(':').append(Math.round(it.progress * 100f))
              .append(':').append(it.previewUrl != null ? it.previewUrl.length() : 0)
              .append(':').append(it.speedBytesPerSec / 8192L)
              .append(':').append(it.downloadedBytes / 65536L);
        }
        return sb.toString();
    }
}
