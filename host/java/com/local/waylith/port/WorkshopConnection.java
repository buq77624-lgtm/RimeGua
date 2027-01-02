package com.local.waylith.port;

/** One render of the connection card. Does not retain the service snapshot or proxy. */
final class WorkshopConnection {
    enum Tone { FAST, CONNECTED, PENDING, OFFLINE }

    final Tone tone;
    final String badge;
    final String nodes;
    final String connectLabel;

    WorkshopConnection(boolean running, LauncherBackend.WorkshopStateSnapshot snap,
                       boolean accelerated, String mode) {
        boolean valid = running && snap.valid;
        boolean connected = valid && !snap.connectedHost.isEmpty();
        int ping = snap.connectedPingMs;
        if (connected) {
            badge = ping > 0 ? ping + " ms" : "已连 CM";
            tone = ping > 0 && ping <= 160 ? Tone.FAST : Tone.CONNECTED;
        } else if (running) {
            badge = accelerated ? "测速中" : "连接中";
            tone = Tone.PENDING;
        } else {
            badge = accelerated ? "加速 · " + WorkshopPresentation.networkLabel(mode) : "加速关 · 直连";
            tone = Tone.OFFLINE;
        }

        String line;
        if (connected) {
            line = "CM 节点：" + snap.connectedHost + (ping > 0 ? " (" + ping + " ms)" : "");
            if (snap.personal && !"Online".equals(snap.sessionState) && !snap.connectPhase.isEmpty())
                line += "\n" + snap.connectPhase;
        } else if (valid && !snap.connectPhase.isEmpty()) {
            line = "状态：" + snap.connectPhase;
        } else {
            line = accelerated ? "CM 节点：等待连接（WebSocket 握手与 TCP 测速）" : "CM 节点：直连 Steam（未启用加速，不测速选节点）";
        }
        nodes = valid && !snap.cdnHost.isEmpty() ? line + "\nCDN 分发：" + snap.cdnHost : line;
        connectLabel = !running ? "立即连接" : (accelerated ? "换节点重连" : "重新连接");
    }

    static String configuration(boolean accelerated, String mode, int cell, int concurrency, String proxy) {
        String network = accelerated ? (proxy.isEmpty() ? "直连" : proxy) : "直连（加速关闭）";
        return "加速：" + (accelerated ? "开" : "关")
                + " · 策略：" + WorkshopPresentation.networkLabel(mode)
                + " · 区域：" + WorkshopPresentation.cellLabel(cell)
                + " · " + concurrency + " 并发"
                + "\n网络：" + network;
    }
}
