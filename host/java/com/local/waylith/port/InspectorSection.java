package com.local.waylith.port;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.text.Layout;
import android.text.TextUtils;
import android.view.View;
import android.view.ViewTreeObserver;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.function.Consumer;
import static com.local.waylith.port.LauncherUi.*;
import static android.view.ViewGroup.LayoutParams.*;

/** Single scroll owner. Only materialize the detail rows the first time they are read. */
final class InspectorSection {
    private final Context c;
    private final Palette p;
    private final LinearLayout panel, header, chip;
    private final TextView action;
    private final Chevron arrow;
    private final String title;
    private View content;
    private TextView excerpt;
    private Consumer<LinearLayout> build;
    private boolean expanded;
    private boolean available = true;

    private InspectorSection(LinearLayout parent, Palette palette, String label, int count) {
        c = parent.getContext();
        p = palette;
        title = label + (count > 0 ? "  ·  " + count : "");
        panel = column(c);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
        lp.topMargin = dp(c, 8);
        parent.addView(panel, lp);

        header = row(c);
        header.setMinimumHeight(dp(c, 50));
        header.setPadding(dp(c, 14), dp(c, 7), dp(c, 10), dp(c, 7));
        header.addView(text(c, title, 14, p.label, true), new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
        chip = row(c);
        chip.setPadding(dp(c, 11), dp(c, 6), dp(c, 9), dp(c, 6));
        action = text(c, "", 12, p.label, true);
        chip.addView(action);
        chip.addView(hGap(c, 5));
        arrow = new Chevron(c);
        chip.addView(arrow, new LinearLayout.LayoutParams(dp(c, 12), dp(c, 12)));
        header.addView(chip);
        panel.addView(header);
        header.setOnClickListener(v -> toggle());
        attachPressMotion(header);
    }

    static void add(LinearLayout parent, Palette p, String title, int count, Consumer<LinearLayout> fill) {
        InspectorSection section = new InspectorSection(parent, p, title, count);
        section.build = fill;
        section.style(false);
    }

    static void introduction(LinearLayout parent, Palette p, String text, boolean truncated) {
        if (text == null || text.trim().isEmpty()) return;
        InspectorSection section = new InspectorSection(parent, p, "模组简介", 0);
        Context c = parent.getContext();
        TextView preview = text(c, text, 14, p.label, false);
        preview.setMaxLines(3);
        preview.setEllipsize(TextUtils.TruncateAt.END);
        preview.setLineSpacing(dp(c, 3), 1f);
        preview.setPadding(dp(c, 14), 0, dp(c, 14), dp(c, 13));
        section.excerpt = preview;
        section.panel.addView(preview);
        section.build = box -> {
            TextView full = text(c, text, 15, p.label, false);
            full.setTextIsSelectable(true);
            full.setLineSpacing(dp(c, 5), 1f);
            full.setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE);
            box.addView(full);
            if (truncated) {
                box.addView(vGap(c, 8));
                box.addView(text(c, "简介过长，剩余内容可在「更多」中查看 About.xml。", 12, p.secondary, false));
            }
            box.addView(vGap(c, 10));
            TextView collapse = neutralButton(c, p, "收起简介", v -> section.toggle());
            collapse.setMinHeight(dp(c, 44));
            box.addView(collapse, new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
        };
        section.style(false);
        preview.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob) -> {
            if (section.expanded) return;
            Layout layout = preview.getLayout();
            if (layout == null || layout.getLineCount() == 0) return;
            int last = layout.getLineCount() - 1;
            boolean clipped = truncated || layout.getEllipsisCount(last) > 0 ||
                    layout.getLineEnd(last) < preview.length() || last >= 3;
            if (clipped != section.available) {
                section.available = clipped;
                section.style(false);
            }
        });
    }

    private static LinearLayout column(Context c) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        return box;
    }

    private void style(boolean animate) {
        String verb = expanded ? "收起" : excerpt == null ? "展开" : "展开全文";
        header.setContentDescription(available ? title + "，" + verb : title);
        header.setClickable(available);
        header.setFocusable(available);
        header.setEnabled(available);
        header.setSelected(expanded);
        chip.setVisibility(available ? View.VISIBLE : View.GONE);
        action.setText(verb);
        int ink = expanded ? p.primaryInk : p.label;
        action.setTextColor(ink);
        arrow.color(ink);
        chip.setBackground(roundRect(c, expanded ? p.primaryBg : p.inputBg, expanded ? 0 : p.cardBorder, 16));
        header.setBackground(tapBg(c, expanded ? p.accentTint : 0, p.rowPressed, 0, 13));
        panel.setBackground(roundRect(c, p.card, expanded ? p.accent : p.cardBorder, 14));
        arrow.animate().cancel();
        int angle = expanded ? 180 : 0;
        if (animate) arrow.animate().rotation(angle).setDuration(160).start();
        else arrow.setRotation(angle);
    }

    private void toggle() {
        if (!available) return;
        if (content == null) {
            LinearLayout box = column(c);
            box.setPadding(dp(c, 14), dp(c, 11), dp(c, 14), dp(c, 13));
            build.accept(box);
            build = null;
            panel.addView(box);
            content = box;
        }
        expanded = !expanded;
        boolean animate = ValueAnimator.areAnimatorsEnabled();
        style(animate);
        if (excerpt != null) excerpt.setVisibility(expanded ? View.GONE : View.VISIBLE);
        content.animate().cancel();
        content.setVisibility(expanded ? View.VISIBLE : View.GONE);
        content.setAlpha(1);
        content.setTranslationY(0);
        if (animate && expanded) {
            content.setAlpha(.5f);
            content.setTranslationY(-dp(c, 4));
            content.animate().alpha(1).translationY(0).setDuration(155).start();
        }
        // Wait for the dialog to resize. Keep the header and first lines in view even
        // after collapsing from the bottom of a long description.
        final boolean open = expanded;
        panel.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
            @Override public boolean onPreDraw() {
                panel.getViewTreeObserver().removeOnPreDrawListener(this);
                if (open == expanded && panel.isAttachedToWindow()) {
                    int reveal = open ? Math.min(panel.getHeight(), dp(c, 155)) : header.getHeight();
                    panel.requestRectangleOnScreen(new Rect(0, 0, panel.getWidth(), reveal), true);
                }
                return true;
            }
        });
    }

    private static final class Chevron extends View {
        private final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();

        Chevron(Context c) {
            super(c);
            pen.setStrokeWidth(dp(c, 1.7f));
            pen.setStyle(Paint.Style.STROKE);
            pen.setStrokeCap(Paint.Cap.ROUND);
            pen.setStrokeJoin(Paint.Join.ROUND);
        }

        void color(int ink) { pen.setColor(ink); invalidate(); }

        @Override protected void onSizeChanged(int w, int h, int oldW, int oldH) {
            path.rewind();
            path.moveTo(.14f*w,.34f*h);
            path.lineTo(.50f*w,.69f*h);
            path.lineTo(.86f*w,.34f*h);
        }

        @Override protected void onDraw(Canvas canvas) { canvas.drawPath(path, pen); }
    }
}
