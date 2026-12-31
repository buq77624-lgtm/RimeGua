package com.local.waylith.port;

import android.animation.ValueAnimator;
import android.content.Context;
import android.text.TextUtils;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.LinearInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.local.waylith.port.LauncherUi.Palette;

/** One instance per toolbar. The activity owns task priority and when to suspend animations. */
final class TaskPill {
    final LinearLayout root;
    private final Context context;
    private final View dot;
    private final TextView titleView;
    private final TextView percentView;
    private final FrameLayout track;
    private final View fill;
    private ValueAnimator animator;
    private float fraction;
    private boolean indeterminate;
    private float phase;
    private int barColor;

    TaskPill(Context context, Palette pal, boolean compactW, Runnable open) {
        this.context = context;
        root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(LauncherUi.roundRect(context, pal.card, pal.cardBorder, 11f));
        root.setClipToOutline(true);
        if (!pal.dark) root.setElevation(LauncherUi.dp(context, 1.2f));
        root.setClickable(true);
        root.setFocusable(true);
        root.setContentDescription("后台任务与进度中心");
        root.setOnClickListener(v -> open.run());
        LauncherUi.attachPressMotion(root);

        LinearLayout pillTopRow = LauncherUi.row(context);
        pillTopRow.setPadding(LauncherUi.dp(context, 10), LauncherUi.dp(context, 5), LauncherUi.dp(context, 10), LauncherUi.dp(context, 4.5f));
        dot = new View(context);
        dot.setBackground(LauncherUi.roundRect(context, pal.accent, 0, 99f));
        LinearLayout.LayoutParams tDotLp = new LinearLayout.LayoutParams(LauncherUi.dp(context, 6.5f), LauncherUi.dp(context, 6.5f));
        tDotLp.rightMargin = LauncherUi.dp(context, 6);
        pillTopRow.addView(dot, tDotLp);

        titleView = LauncherUi.text(context, "后台任务", 11.5f, pal.label, true);
        titleView.setSingleLine(true);
        titleView.setEllipsize(TextUtils.TruncateAt.END);
        if (compactW)
        {
            pillTopRow.addView(titleView, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        else
        {
            titleView.setMaxWidth(LauncherUi.dp(context, 138));
            pillTopRow.addView(titleView, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        percentView = LauncherUi.text(context, "", 11f, pal.accent, true);
        percentView.setTypeface(LauncherUi.FONT_MONO);
        percentView.setPadding(LauncherUi.dp(context, 7), 0, 0, 0);
        pillTopRow.addView(percentView);
        root.addView(pillTopRow);

        track = new FrameLayout(context)
        {
            @Override protected void onSizeChanged(int w, int h, int oldw, int oldh)
            {
                super.onSizeChanged(w, h, oldw, oldh);
                layoutBar();
            }
        };
        track.setBackgroundColor(pal.inputBg);
        fill = new View(context);
        barColor = pal.accent;
        fill.setBackgroundColor(pal.accent);
        track.addView(fill, new FrameLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT));
        root.addView(track, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, LauncherUi.dp(context, 3)));
        root.setMinimumWidth(LauncherUi.dp(context, 96));
        root.setVisibility(View.GONE);
    }

    void running(Palette pal, String title, int pct, String speedStr, int activeTotal) {
        boolean wasHidden = (root.getVisibility() != View.VISIBLE);
        root.setVisibility(View.VISIBLE);
        if (wasHidden)
        {
            root.setAlpha(0f);
            root.setTranslationY(-LauncherUi.dp(context, 10f));
            root.setScaleX(0.92f);
            root.setScaleY(0.92f);
            root.animate().alpha(1f).translationY(0f).scaleX(1f).scaleY(1f)
                .setDuration(260L).setInterpolator(new android.view.animation.OvershootInterpolator(1.4f)).start();
        }
        if (activeTotal > 1) title = title + " 等" + activeTotal + "项";
        titleView.setText(title);
        percentView.setText(TaskPresentation.progress(pct, speedStr, activeTotal));
        percentView.setTextColor(pal.accent);
        dot.setBackground(LauncherUi.roundRect(context, pal.accent, 0, 99f));
        LauncherUi.attachBreathPulse(dot);
        int borderColor = (pal.accent & 0x00FFFFFF) | 0x7A000000;
        root.setBackground(LauncherUi.roundRect(context, pal.card, borderColor, 11f));

        track.setVisibility(View.VISIBLE);
        if (barColor != pal.accent)
        {
            barColor = pal.accent;
            fill.setBackgroundColor(pal.accent);
        }
        if (pct < 0)
        {
            indeterminate = true;
            ensureAnimation();
        }
        else
        {
            indeterminate = false;
            stopAnimation();
            fraction = Math.max(0.02f, Math.min(1f, pct / 100f));
        }
        layoutBar();
    }

    void idle(Palette pal, LauncherTaskManager.TaskItem newestUnread, int unreadCnt, int records) {
        stopAnimation();
        LauncherUi.stopBreathPulse(dot);
        indeterminate = false;

        if (newestUnread != null)
        {
            boolean wasHidden = (root.getVisibility() != View.VISIBLE);
            String prevText = titleView.getText() != null ? titleView.getText().toString() : "";
            root.setVisibility(View.VISIBLE);
            boolean isErr = (newestUnread.state == LauncherTaskManager.STATE_ERROR);
            boolean isCan = (newestUnread.state == LauncherTaskManager.STATE_CANCELLED);
            int tone = isErr ? pal.red : (isCan ? pal.orange : pal.green);
            String badge = unreadCnt > 1 ? (unreadCnt + "项") : (isErr ? "失败" : (isCan ? "已停" : "完成"));
            String prefix = isErr ? "! " : (isCan ? "× " : "✓ ");
            String nextTitle = prefix + newestUnread.title;
            titleView.setText(nextTitle);
            percentView.setText(badge);
            percentView.setTextColor(tone);
            dot.setBackground(LauncherUi.roundRect(context, tone, 0, 99f));
            root.setBackground(LauncherUi.roundRect(context, pal.card, (tone & 0x00FFFFFF) | 0x72000000, 11f));
            track.setVisibility(View.VISIBLE);
            if (barColor != tone)
            {
                barColor = tone;
                fill.setBackgroundColor(tone);
            }
            fraction = 1f;
            layoutBar();
            if (wasHidden || !nextTitle.equals(prevText))
            {
                LauncherUi.popBadge(root);
            }
            return;
        }

        if (records > 0)
        {
            root.setVisibility(View.VISIBLE);
            titleView.setText("后台任务");
            percentView.setText(String.valueOf(records));
            percentView.setTextColor(pal.secondary);
            dot.setBackground(LauncherUi.roundRect(context, pal.tertiary, 0, 99f));
            root.setBackground(LauncherUi.roundRect(context, pal.card, pal.cardBorder, 11f));
            track.setVisibility(View.GONE);
            return;
        }

        root.setVisibility(View.GONE);
    }

    void stopAnimation() {
        if (animator != null)
        {
            try { animator.cancel(); } catch (Throwable ignored) {}
            animator = null;
        }
    }

    private void layoutBar() {
        if (track == null || fill == null) return;
        int w = track.getWidth();
        if (w <= 0) return;
        ViewGroup.LayoutParams raw = fill.getLayoutParams();
        if (raw == null) raw = new FrameLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT);
        if (indeterminate)
        {
            int segW = Math.max(LauncherUi.dp(context, 26), Math.round(w * 0.36f));
            if (raw.width != segW)
            {
                raw.width = segW;
                fill.setLayoutParams(raw);
            }
            float travel = w + segW;
            fill.setTranslationX(-segW + travel * phase);
        }
        else
        {
            int fillW = fraction <= 0f ? 0
                : Math.max(LauncherUi.dp(context, 4), Math.round(w * Math.max(0f, Math.min(1f, fraction))));
            if (raw.width != fillW)
            {
                raw.width = fillW;
                fill.setLayoutParams(raw);
            }
            fill.setTranslationX(0f);
        }
    }

    private void ensureAnimation() {
        if (animator != null)
        {
            if (!animator.isRunning()) animator.start();
            return;
        }
        animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(1150L);
        animator.setRepeatCount(ValueAnimator.INFINITE);
        animator.setInterpolator(new LinearInterpolator());
        animator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener()
        {
            @Override public void onAnimationUpdate(ValueAnimator va)
            {
                phase = (Float) va.getAnimatedValue();
                layoutBar();
            }
        });
        animator.start();
    }
}
