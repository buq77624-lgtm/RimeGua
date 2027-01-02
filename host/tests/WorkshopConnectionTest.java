package com.local.waylith.port;

import com.local.waylith.port.WorkshopConnection.Tone;

public final class WorkshopConnectionTest {
    private static void check(boolean value) {
        if (!value) throw new AssertionError("unexpected workshop connection status");
    }

    public static void main(String[] args) {
        LauncherBackend.WorkshopStateSnapshot snap = new LauncherBackend.WorkshopStateSnapshot();
        snap.connectedHost = "Node-A";
        snap.cdnHost = "Node-B";
        snap.connectPhase = "phase";
        snap.connectedPingMs = 140;
        for (int flags = 0; flags < 8; flags++) {
            boolean running = (flags & 1) != 0;
            boolean accelerated = (flags & 2) != 0;
            snap.valid = (flags & 4) != 0;
            WorkshopConnection c = new WorkshopConnection(running, snap, accelerated, "ws");
            check(c.nodes.contains("Node-A") == (running && snap.valid));
            check(c.nodes.contains("Node-B") == (running && snap.valid));
            check(c.tone == (!running ? Tone.OFFLINE : snap.valid ? Tone.FAST : Tone.PENDING));
            check(c.connectLabel.equals(!running ? "立即连接" : accelerated ? "换节点重连" : "重新连接"));
            check(!c.nodes.contains("phase"));
        }
        snap.valid = true;
        for (int ping : new int[]{-1, 0, 1, 159, 160, 161, 1100}) {
            snap.connectedPingMs = ping;
            WorkshopConnection c = new WorkshopConnection(true, snap, false, "off");
            check(c.badge.equals(ping > 0 ? ping+" ms" : "已连 CM"));
            check((c.tone == Tone.FAST) == (ping > 0 && ping <= 160));
            check(c.nodes.endsWith("\nCDN 分发：Node-B"));
            check(snap.connectedPingMs == ping);
        }
        snap.personal = true;
        snap.sessionState = "NeedCode";
        check(new WorkshopConnection(true,snap,true,"auto").nodes.contains("phase"));
        snap.sessionState = "Online";
        check(!new WorkshopConnection(true,snap,true,"auto").nodes.contains("phase"));
        snap.connectedHost = "";
        check(new WorkshopConnection(true, snap, true, "ws").nodes.equals("状态：phase\nCDN 分发：Node-B"));
        check(WorkshopConnection.configuration(true, "ws", 140, 4, "").equals(
                "加速：开 · 策略：仅 WebSocket · 区域：上海 · 4 并发\n网络：直连"));
        check(!WorkshopConnection.configuration(false, "off", 0, 8, "unused").contains("unused"));
        System.out.println("PASS service flags, stale CM/CDN, 160 ms boundary and direct network display");
    }
}
