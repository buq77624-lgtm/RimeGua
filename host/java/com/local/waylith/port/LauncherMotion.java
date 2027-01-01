package com.local.waylith.port;

import android.animation.ValueAnimator;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.PathInterpolator;

/** Visual feedback only. Android still dispatches the click, long press and scroll. */
final class LauncherMotion {
    private LauncherMotion() {}

    private static final PathInterpolator PRESS = new PathInterpolator(.2f, 0, .2f, 1);
    private static final PathInterpolator SETTLE = new PathInterpolator(.16f, 1, .3f, 1);

    private static final View.OnTouchListener CONTACT = (view, event) -> {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN && ValueAnimator.areAnimatorsEnabled()) {
            // A full-width row should move only a few pixels, like a small button.
            int width = Math.max(1, view.getWidth());
            float scale = Math.max(.968f, 1f - LauncherUi.dp(view.getContext(), 4) / (float) width);
            view.animate().scaleX(scale).scaleY(scale).setDuration(72).setInterpolator(PRESS).start();
        } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            if (ValueAnimator.areAnimatorsEnabled()) {
                view.animate().scaleX(1f).scaleY(1f).setDuration(155).setInterpolator(SETTLE).start();
            } else {
                view.setScaleX(1f);
                view.setScaleY(1f);
            }
        }
        return false;
    };

    static void attach(View v) { v.setOnTouchListener(CONTACT); }

    static void revealPane(View pane, int direction) {
        if (direction == 0 || !ValueAnimator.areAnimatorsEnabled()) return;
        int sign = pane.getResources().getConfiguration().getLayoutDirection() == View.LAYOUT_DIRECTION_RTL
                ? -direction : direction;
        pane.setTranslationX(sign * LauncherUi.dp(pane.getContext(), 12));
        pane.setAlpha(.72f);
        pane.animate().translationX(0f).alpha(1f).setDuration(175).setInterpolator(SETTLE).start();
    }

    static void enter(View sheet) {
        if (!ValueAnimator.areAnimatorsEnabled()) return;
        sheet.setAlpha(0f);
        sheet.setScaleX(.975f);
        sheet.setScaleY(.975f);
        sheet.setTranslationY(LauncherUi.dp(sheet.getContext(), 10f));
        sheet.animate().alpha(1f).scaleX(1f).scaleY(1f).translationY(0f)
                .setDuration(190).setInterpolator(SETTLE).start();
    }
}
