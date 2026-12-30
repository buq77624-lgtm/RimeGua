package com.local.waylith.port;

import android.content.Context;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;
import java.util.Locale;

import com.local.waylith.port.LauncherBackend.ModInspectItem;
import com.local.waylith.port.LauncherBackend.ModIssue;
import com.local.waylith.port.LauncherUi.Palette;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;
import static com.local.waylith.port.LauncherUi.dp;

/** Reusable mod list rows. The adapters own the current binding and attach actions once per row. */
final class ModRows {
    private ModRows() {}

    // One summary per recycled row. Always replace text and severity together.
    static final class Summary {
        String text;
        int severity;

        void inactive(ModInspectItem item) {
            String id = item.packageId;
            if (id == null || id.isEmpty()) id = item.folderName == null ? "" : item.folderName;
            boolean old = !item.isOfficial && !LauncherBackend.modSupports17(item);
            boolean prep = item.active && !item.isOfficial && item.dllCount > 0 && !item.preppedV16;
            severity = old || prep ? 1 : 0;
            text = id + (item.isOfficial ? " · 官方 DLC" : "")
                + (old ? " · 旧版" : "") + (prep ? " · 待预编译" : "");
        }

        void active(String id, ModInspectItem item, List<ModIssue> issues) {
            ModIssue primary = null;
            int count = 0;
            if (issues != null) {
                for (ModIssue issue : issues) {
                    if (issue.severity >= 1) count++;
                    if (primary == null || issue.severity > primary.severity) primary = issue;
                }
            }
            severity = primary == null ? 0 : primary.severity;
            if (severity > 0) {
                text = primary.message + (count > 1 ? " (+" + (count - 1) + ")" : "");
            } else if (item != null && item.isOfficial) {
                text = id + " · 官方扩展";
            } else {
                text = primary == null ? id : id + " · " + primary.message;
            }
        }
    }

    static String slotLabel(int index) {
        int number = index + 1;
        return (number < 10 ? "#00" : number < 100 ? "#0" : "#") + number;
    }

    static String initial(String name) {
        if (name == null || name.isEmpty()) return "M";
        return name.substring(0, name.offsetByCodePoints(0, 1)).toUpperCase(Locale.US);
    }

    static boolean hasPreviewPath(ModInspectItem item) {
        return item != null && item.absPath != null && !item.absPath.isEmpty();
    }

    abstract static class Row {
        final LinearLayout row;
        final FrameLayout thumbBox;
        final ImageView iv;
        final TextView fb, nm, sub, checkBadge;
        int boundPos;
        ModInspectItem boundItem;
        String boundRawId, boundNorm;
        final Summary summary = new Summary();
        private Palette rowPalette, badgePalette;
        private int lastFill, lastStroke;
        private boolean lastChecked;

        // Keep this row's drawable while its visual state is unchanged.
        final void highlight(Palette pal, int fill, int stroke) {
            if (rowPalette == pal && lastFill == fill && lastStroke == stroke) return;
            rowPalette = pal;
            lastFill = fill;
            lastStroke = stroke;
            Context c = row.getContext();
            row.setBackground(fill == 0 && stroke == 0
                ? LauncherUi.tapBg(c, 0, pal.rowPressed, 0, 0f)
                : LauncherUi.roundRect(c, fill, stroke, 0f));
        }

        final void badge(Palette pal, boolean checked, boolean destructive) {
            if (badgePalette == pal && lastChecked == checked) return;
            badgePalette = pal;
            lastChecked = checked;
            int fill = destructive ? pal.red : pal.accent;
            int ink = destructive ? (pal.dark ? pal.primaryInk : 0xFFFFFFFF)
                : (pal.ba && !pal.dark ? 0xFFFFFFFF : pal.goldInk);
            checkBadge.setText(checked ? "✓" : "");
            checkBadge.setTextColor(checked ? ink : pal.tertiary);
            checkBadge.setBackground(LauncherUi.roundRect(row.getContext(),
                checked ? fill : pal.inputBg, checked ? 0 : pal.cardBorder, 99f));
        }

        Row(Context c, LauncherUi.Palette pal, boolean compact, int badgeInk) {
            row = LauncherUi.row(c);
            row.setClickable(true);
            row.setFocusable(true);

            thumbBox = new FrameLayout(c);
            thumbBox.setBackground(LauncherUi.roundRect(c, pal.inputBg, pal.cardBorder, 7f));
            thumbBox.setClipToOutline(true);
            fb = LauncherUi.text(c, "M", 12f, pal.secondary, true);
            fb.setGravity(Gravity.CENTER);
            thumbBox.addView(fb, new FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT));
            iv = new ImageView(c);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            thumbBox.addView(iv, new FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT));

            nm = LauncherUi.text(c, "", compact ? 13f : 13.5f, pal.label, true);
            nm.setSingleLine(true);
            nm.setEllipsize(TextUtils.TruncateAt.END);
            sub = LauncherUi.text(c, "", 11f, pal.secondary, false);
            sub.setSingleLine(true);
            sub.setEllipsize(TextUtils.TruncateAt.END);
            sub.setPadding(0, dp(c, 1.5f), 0, 0);

            checkBadge = LauncherUi.text(c, "", 12.5f, badgeInk, true);
            checkBadge.setTag("select_handle");
            checkBadge.setGravity(Gravity.CENTER);
            checkBadge.setVisibility(View.GONE);
            checkBadge.setLayoutParams(new LinearLayout.LayoutParams(dp(c, 24), dp(c, 24)));
        }

        final void addContent(int thumbWidth, int thumbHeight, int gapBefore, int gapAfter) {
            Context c = row.getContext();
            row.addView(thumbBox, new LinearLayout.LayoutParams(dp(c, thumbWidth), dp(c, thumbHeight)));
            row.addView(LauncherUi.hGap(c, gapBefore));
            LinearLayout info = new LinearLayout(c);
            info.setOrientation(LinearLayout.VERTICAL);
            info.addView(nm);
            info.addView(sub);
            row.addView(info, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f));
            row.addView(LauncherUi.hGap(c, gapAfter));
        }
    }

    static final class Inactive extends Row {
        final TextView btnEnable;

        Inactive(Context c, LauncherUi.Palette pal, boolean compact) {
            super(c, pal, compact, pal.goldInk);
            row.setMinimumHeight(dp(c, compact ? 46 : 50));
            int vertical = dp(c, compact ? 6 : 7);
            row.setPadding(dp(c, compact ? 8 : 10), vertical, dp(c, compact ? 8 : 12), vertical);
            if (compact) addContent(34, 24, 7, 6);
            else addContent(44, 28, 9, 8);

            btnEnable = LauncherUi.tintedButton(c, pal, compact ? "启用" : "+ 启用", null);
            pad(btnEnable, compact ? 9 : 11, compact ? 5 : 5.5f);
            btnEnable.setTextSize(12f);
            row.addView(btnEnable);
            row.addView(checkBadge);
        }

        void bind(int position, ModInspectItem item, ModSelection selection, Palette pal) {
            boundItem = item;
            boundPos = position;
            boundRawId = item.packageId;
            boundNorm = LauncherBackend.normalizePkgId(boundRawId);
            boolean selecting = selection.enabled();
            boolean checked = selecting && !boundNorm.isEmpty() && selection.contains(boundNorm);
            boolean anchor = selecting && !boundNorm.isEmpty() && selection.isAnchor(boundNorm);
            highlight(pal, checked || anchor ? pal.accentTint : 0, anchor ? pal.accent : 0);
            visible(btnEnable, !selecting);
            visible(checkBadge, selecting);
            if (selecting) {
                badge(pal, checked, false);
                checkBadge.setAlpha(boundNorm.isEmpty() ? 0.35f : 1f);
            }
            nm.setText(item.name != null ? item.name : item.folderName);
            summary.inactive(item);
            sub.setText(summary.text);
            sub.setTextColor(item.isOfficial ? pal.accent : summary.severity > 0 ? pal.orange : pal.secondary);
            fb.setText(initial(item.name));
        }
    }

    enum Mode { NORMAL, SELECT, MOVING, TARGET }

    static Mode mode(int pickedSlot, int slot, boolean selecting) {
        if (pickedSlot >= 0) return pickedSlot == slot ? Mode.MOVING : Mode.TARGET;
        return selecting ? Mode.SELECT : Mode.NORMAL;
    }

    static final class Active extends Row {
        final View strip, gapCtrl, gapPlace;
        final TextView ord, btnDisable, coreTag, btnPickChip, pickingTag, btnPlaceAbove, btnPlaceBelow;
        final LinearLayout gripHandle;
        int boundSlotIdx;
        String boundDisplayName;
        boolean boundIsSelfPicked;

        Active(Context c, LauncherUi.Palette pal, boolean compact) {
            super(c, pal, compact, 0xFFFFFFFF);
            row.setMinimumHeight(dp(c, compact ? 46 : 52));
            pad(row, compact ? 7 : 10, compact ? 6 : 7);
            strip = new View(c);
            row.addView(strip, new LinearLayout.LayoutParams(dp(c, compact ? 2.5f : 3f), dp(c, compact ? 28 : 30)));
            row.addView(LauncherUi.hGap(c, compact ? 4 : 7));

            ord = LauncherUi.text(c, "#001", compact ? 10.5f : 11f, pal.label, true);
            ord.setTypeface(LauncherUi.FONT_MONO);
            ord.setGravity(Gravity.CENTER);
            ord.setMinWidth(dp(c, compact ? 36 : 44));
            pad(ord, compact ? 4 : 6, compact ? 4 : 5);
            ord.setClickable(true);
            ord.setFocusable(true);
            LauncherUi.attachPressMotion(ord);
            row.addView(ord);
            row.addView(LauncherUi.hGap(c, compact ? 5 : 7));
            if (compact) addContent(30, 22, 6, 4);
            else addContent(42, 26, 8, 6);

            LinearLayout ctrl = LauncherUi.row(c);
            btnDisable = LauncherUi.destructiveButton(c, pal, "×", null);
            pad(btnDisable, compact ? 7 : 9, compact ? 4 : 5);
            btnDisable.setTextSize(12.5f);
            ctrl.addView(btnDisable);
            coreTag = LauncherUi.tag(c, "核心", pal.inputBg, pal.tertiary);
            ctrl.addView(coreTag);
            gapCtrl = LauncherUi.hGap(c, compact ? 4 : 5);
            ctrl.addView(gapCtrl);
            gripHandle = grip(c, pal, compact);
            ctrl.addView(gripHandle);
            btnPickChip = LauncherUi.tintedButton(c, pal, "拎起", null);
            pad(btnPickChip, 9, 5);
            btnPickChip.setTextSize(11.5f);
            ctrl.addView(btnPickChip);
            pickingTag = LauncherUi.goldTag(c, pal, "移动中");
            ctrl.addView(pickingTag);
            btnPlaceAbove = LauncherUi.tintedButton(c, pal, "放上面", null);
            pad(btnPlaceAbove, 8, 5);
            btnPlaceAbove.setTextSize(11.5f);
            ctrl.addView(btnPlaceAbove);
            gapPlace = LauncherUi.hGap(c, 5);
            ctrl.addView(gapPlace);
            btnPlaceBelow = LauncherUi.neutralButton(c, pal, "放下面", null);
            pad(btnPlaceBelow, 8, 5);
            btnPlaceBelow.setTextSize(11.5f);
            ctrl.addView(btnPlaceBelow);
            ctrl.addView(checkBadge);
            row.addView(ctrl);
        }

        private int shownSlot = -1;
        private int shownSeverity = -1;
        private boolean shownMoving;
        private Palette slotPalette;

        void bind(int position, String rawId, ModLists lists, LauncherBackend.LoadOrderDiag diag,
                  int pickedSlot, String recent, boolean canDrag, Palette pal) {
            boundPos = position;
            boundSlotIdx = lists.activeSlots.get(position);
            boundRawId = rawId;
            boundNorm = LauncherBackend.normalizePkgId(rawId);
            boundItem = lists.byId.get(boundNorm);
            boundDisplayName = boundItem != null && boundItem.name != null && !boundItem.name.isEmpty()
                ? boundItem.name : rawId;
            boolean core = ModLists.CORE.equals(boundNorm);
            Mode mode = mode(pickedSlot, boundSlotIdx, lists.active.enabled());
            boundIsSelfPicked = mode == Mode.MOVING;
            boolean selectable = mode == Mode.SELECT && !core;
            boolean checked = selectable && lists.active.contains(boundNorm);
            boolean anchor = selectable && lists.active.isAnchor(boundNorm);
            if (boundIsSelfPicked) highlight(pal, pal.accentTint, pal.accent);
            else if (anchor || checked) highlight(pal, pal.redTint, anchor ? pal.red : 0);
            else highlight(pal, boundNorm.equals(recent) ? pal.greenTint : 0, 0);

            summary.active(rawId, boundItem, diag == null ? null : diag.byPkg.get(boundNorm));
            bindSlot(pal);
            visible(thumbBox, boundItem != null);
            if (boundItem != null) fb.setText(initial(boundDisplayName));
            nm.setText(boundDisplayName);
            sub.setText(summary.text);
            sub.setTextColor(summary.severity >= 2 ? pal.red : summary.severity == 1 ? pal.orange : pal.secondary);
            showControls(mode, core, canDrag);
            if (selectable) badge(pal, checked, true);
        }

        private void bindSlot(Palette pal) {
            if (shownSlot != boundSlotIdx) {
                shownSlot = boundSlotIdx;
                ord.setText(slotLabel(shownSlot));
                ord.setContentDescription("槽位 #" + (shownSlot + 1) + "，点击拎起或长按跳转");
            }
            if (slotPalette == pal && shownSeverity == summary.severity && shownMoving == boundIsSelfPicked) return;
            slotPalette = pal;
            shownSeverity = summary.severity;
            shownMoving = boundIsSelfPicked;
            boolean error = shownSeverity >= 2;
            boolean warn = shownSeverity == 1;
            Context c = row.getContext();
            strip.setBackground(LauncherUi.roundRect(c, error ? pal.red : warn ? pal.orange : pal.green, 0, 2f));
            ord.setTextColor(shownMoving ? pal.primaryInk : error ? pal.red : warn ? pal.orange : pal.label);
            int color = shownMoving ? pal.accent : error ? pal.redTint : warn ? pal.orangeTint : pal.inputBg;
            ord.setBackground(LauncherUi.roundRect(c, color, 0, 6f));
        }

        // Always bind every control. A recycled row may have belonged to another mode or to Core.
        void showControls(Mode mode, boolean core, boolean canDrag) {
            boolean normal = mode == Mode.NORMAL;
            boolean moving = mode == Mode.MOVING;
            boolean placing = moving || mode == Mode.TARGET;
            visible(btnDisable, normal && !core);
            visible(coreTag, !placing && core);
            visible(gapCtrl, normal);
            visible(gripHandle, normal && canDrag);
            visible(btnPickChip, normal && !canDrag);
            visible(checkBadge, mode == Mode.SELECT && !core);
            visible(pickingTag, moving);
            visible(btnPlaceAbove, mode == Mode.TARGET);
            visible(gapPlace, placing);
            visible(btnPlaceBelow, placing);
            if (placing) btnPlaceBelow.setText(moving ? "取消" : "放下面");
        }
    }

    private static void visible(View view, boolean show) {
        view.setVisibility(show ? View.VISIBLE : View.GONE);
    }

    private static void pad(View view, float horizontal, float vertical) {
        int x = dp(view.getContext(), horizontal);
        int y = dp(view.getContext(), vertical);
        view.setPadding(x, y, x, y);
    }

    private static LinearLayout grip(Context c, LauncherUi.Palette pal, boolean compact) {
        LinearLayout grip = new LinearLayout(c);
        grip.setTag("drag_handle");
        grip.setOrientation(LinearLayout.VERTICAL);
        grip.setGravity(Gravity.CENTER);
        grip.setBackground(LauncherUi.tapBg(c, pal.inputBg, pal.separator, pal.cardBorder, 9f));
        grip.setMinimumWidth(dp(c, compact ? 34 : 44));
        grip.setMinimumHeight(dp(c, 32));
        pad(grip, compact ? 7 : 10, compact ? 6 : 7);
        grip.setClickable(true);
        grip.setFocusable(true);
        grip.setContentDescription("按住拖动调整顺序或点击拎起");
        for (int i = 0; i < 3; i++) {
            View line = new View(c);
            line.setBackground(LauncherUi.roundRect(c, pal.secondary, 0, 1.5f));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(c, 16), dp(c, 2));
            if (i > 0) lp.topMargin = dp(c, 3.2f);
            grip.addView(line, lp);
        }
        return grip;
    }
}
