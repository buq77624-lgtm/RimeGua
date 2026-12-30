package com.local.waylith.port;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Shared responsive layout primitives for the launcher tabs. */
final class LauncherLayout {
    private LauncherLayout() {}

    static LinearLayout columns(Context context, boolean compact, View left, float leftWeight,
                                View right, float rightWeight, float gapDp, int rowHeight)
    {
        if (compact)
        {
            LinearLayout col = new LinearLayout(context);
            col.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams lpL = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lpL.bottomMargin = LauncherUi.dp(context, gapDp);
            col.addView(left, lpL);
            col.addView(right, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            return col;
        }
        LinearLayout r = new LinearLayout(context);
        r.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams lpL = new LinearLayout.LayoutParams(0, rowHeight, leftWeight);
        lpL.rightMargin = LauncherUi.dp(context, gapDp);
        r.addView(left, lpL);
        r.addView(right, new LinearLayout.LayoutParams(0, rowHeight, rightWeight));
        return r;
    }

    static View header(Context context, LauncherUi.Palette pal, boolean phone, boolean phonePort,
                       String kickerStr, String titleStr, View rightAccessory)
    {
        boolean stackAcc = phonePort
            && rightAccessory instanceof LinearLayout
            && ((LinearLayout) rightAccessory).getChildCount() >= 2;
        if (stackAcc)
        {
            LinearLayout col = new LinearLayout(context);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setPadding(LauncherUi.dp(context, 14), LauncherUi.dp(context, 10), LauncherUi.dp(context, 14), LauncherUi.dp(context, 8));
            if (pal.ba) col.addView(LauncherUi.kicker(context, pal, kickerStr));
            TextView t = LauncherUi.text(context, titleStr, 15.5f, pal.label, true);
            t.setPadding(0, LauncherUi.dp(context, 2), 0, 0);
            col.addView(t);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.topMargin = LauncherUi.dp(context, 8);
            col.addView(scrollWrap(context, rightAccessory), rlp);
            return col;
        }
        LinearLayout wrap = LauncherUi.row(context);
        wrap.setPadding(LauncherUi.dp(context, phone ? 14 : 18), LauncherUi.dp(context, phone ? 10 : 14),
            LauncherUi.dp(context, phone ? 14 : 16), LauncherUi.dp(context, phone ? 7 : 8));
        LinearLayout left = new LinearLayout(context);
        left.setOrientation(LinearLayout.VERTICAL);
        if (pal.ba) left.addView(LauncherUi.kicker(context, pal, kickerStr));
        TextView t = LauncherUi.text(context, titleStr, phone ? 15.5f : 17f, pal.label, true);
        t.setPadding(0, LauncherUi.dp(context, phone ? 2 : 3), 0, 0);
        left.addView(t);
        wrap.addView(left, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (rightAccessory != null) wrap.addView(rightAccessory);
        return wrap;
    }

    static View scrollWrap(Context context, View child)
    {
        HorizontalScrollView hsv = new HorizontalScrollView(context);
        hsv.setHorizontalScrollBarEnabled(false);
        hsv.setFillViewport(true);
        hsv.addView(child);
        return hsv;
    }
}
