package com.local.waylith.port;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import static com.local.waylith.port.LauncherUi.*;

/** One owner for the inspector window, scrolling viewport and local preview bitmap. */
final class ModInspectorDialog {
    private ModInspectorDialog() {}

    private static Bitmap preview(LauncherBackend.ModDetailInfo detail) {
        if (detail == null || detail.previewFile == null || !detail.previewFile.isFile()) return null;
        try {
            String path = detail.previewFile.getAbsolutePath();
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(path, opts);
            int edge = Math.max(opts.outWidth, opts.outHeight);
            if (edge <= 0) return null;
            opts.inSampleSize = 1;
            while (edge / opts.inSampleSize > 720) opts.inSampleSize *= 2;
            opts.inJustDecodeBounds = false;
            return BitmapFactory.decodeFile(path, opts);
        } catch (RuntimeException | OutOfMemoryError ignored) {
            return null;
        }
    }

    static Dialog show(
        final Context c,
        final LauncherBackend.ModInspectItem mod,
        final LauncherBackend.ModDetailInfo detail,
        final Runnable onWorkshop,
        final int missingCount,
        final Runnable onMissing,
        final Runnable onSource,
        final Runnable onSourceMissing,
        final String binding,
        final java.util.function.Consumer<Dialog> manageBinding,
        final Runnable onOpenDir,
        final Runnable onViewAbout,
        final Runnable onCopyId,
        final java.util.function.Consumer<Dialog> onHistory)
    {
        Palette p = currentPalette(c);
        final Dialog dlg = new Dialog(c);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dlg.setCancelable(true);

        LinearLayout sheet = new LinearLayout(c) {
            @Override protected void onMeasure(int width, int height) {
                int cap = (int) (getResources().getDisplayMetrics().heightPixels * 0.84f);
                if (MeasureSpec.getMode(height) != MeasureSpec.UNSPECIFIED)
                    cap = Math.min(cap, MeasureSpec.getSize(height));
                super.onMeasure(width, MeasureSpec.makeMeasureSpec(cap, MeasureSpec.AT_MOST));
            }
        };
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setBackground(roundRect(c, p.card | 0xff000000, p.cardBorder, 20f));
        int hPad = dp(c, screenWidthDp(c) < 460f ? 14 : 20);
        sheet.setPadding(hPad, dp(c, 16), hPad, dp(c, 14));

        // The footer is always outside the only vertical scrolling surface.
        LinearLayout body = new LinearLayout(c);
        body.setOrientation(LinearLayout.VERTICAL);
        ScrollView bodyScroll = new ScrollView(c);
        bodyScroll.addView(body, new ScrollView.LayoutParams(-1, -2));
        sheet.addView(bodyScroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Bitmap preview = preview(detail);
        if (preview != null) dlg.setOnDismissListener(ignored -> {
            if (!preview.isRecycled()) preview.recycle();
        });
        ModInspectorView.addHeader(c, p, body, mod, preview);
        if (manageBinding != null)
            ModInspectorView.binding(c, p, body, binding, () -> manageBinding.accept(dlg));

        ModInspectorView.addSummary(c, p, body, mod, detail,
                LauncherBackend.displayCompactPath(c, new java.io.File(mod.absPath)),
                missingCount, onMissing, onSourceMissing, dlg::dismiss);
        LinearLayout btns = ModInspectorView.footer(c, p, dlg::dismiss, onWorkshop, onSource,
                onOpenDir, onViewAbout, onCopyId, onHistory == null ? null : () -> onHistory.accept(dlg));
        LinearLayout.LayoutParams foot = new LinearLayout.LayoutParams(-1, -2);
        foot.topMargin = dp(c, 12);
        sheet.addView(btns, foot);

        dlg.setContentView(sheet);
        Window w = dlg.getWindow();
        if (w != null)
        {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            WindowManager.LayoutParams lp = w.getAttributes();
            lp.width = dialogWidthPx(c, 580);
            lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
            lp.dimAmount = 0.48f;
            w.setAttributes(lp);
            w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        }
        dlg.show();
        animateSheetEnter(sheet);
        return dlg;
    }
}
