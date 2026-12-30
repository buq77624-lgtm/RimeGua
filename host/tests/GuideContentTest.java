package com.local.waylith.port;

import java.util.Arrays;
import java.util.Locale;

public class GuideContentTest {
    public static void main(String[] args) {
        GuideContent guide = GuideContent.create(22, 7, 4, 31, 15);
        int[] tabs = {22, 22, 22, 7, 4, 31, 15, 22};
        if (!Arrays.equals(tabs, guide.tabs) || guide.steps.length != tabs.length)
            throw new AssertionError("step destinations");
        for (int i = 0; i < tabs.length; i++) {
            GuideSpotlightOverlay.StepSpec step = guide.steps[i];
            if (!step.kicker.startsWith(String.format(Locale.US, "%02d //", i + 1))
                    || step.title.isEmpty() || step.body.isEmpty() || step.markerLabel.isEmpty()
                    || step.showSwipeHint != (i == 2))
                throw new AssertionError("guide step " + i);
        }
        guide.tabs[0] = -1;
        guide.steps[1].badges[0] = "changed";
        GuideContent next = GuideContent.create(22, 7, 4, 31, 15);
        if (next.tabs[0] != 22 || "changed".equals(next.steps[1].badges[0]))
            throw new AssertionError("shared state after reopening");
        System.out.println("PASS guide pages, destinations, swipe hint and reopen isolation");
    }
}
