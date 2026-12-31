package com.local.waylith.port;

public final class LauncherViewportTest {
    public static void main(String[] args) {
        float[] widths = {320, 399.99f, 400, 459.99f, 460, 480, 599.99f, 600, 719.99f,
                720, 819.99f, 820, 839.99f, 840, 960, 1200};
        int cases = 0;
        for (float w : widths) for (float h : widths) {
            LauncherViewport screen = new LauncherViewport(w, h);
            boolean phone = w < 600 || h < 600;
            if (screen.phone != phone || screen.portrait != (phone && w < h)
                    || screen.landscape != (phone && w >= h)
                    || screen.narrow != (w < 460) || screen.compact != (w < 720)
                    || screen.shortHeight != (h < 480) || screen.actionIcons != (w >= 400)
                    || screen.separateProgress != (w < 820 || screen.portrait)
                    || screen.sideMargin != (phone ? 14 : w >= 840 ? 28 : 18))
                throw new AssertionError(w + " x " + h);
            cases++;
        }
        System.out.println("PASS " + cases + " viewport combinations including fractional dp boundaries");
    }
}
