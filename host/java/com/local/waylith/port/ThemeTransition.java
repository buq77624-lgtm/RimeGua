package com.local.waylith.port;

import android.animation.ValueAnimator;
import android.view.View;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.ListView;
import android.widget.ScrollView;
import java.util.ArrayDeque;

/** Save only coordinates during a theme change. Never keep a bitmap or the previous view tree. */
final class ThemeTransition {
    private final ArrayDeque<Integer> vertical = new ArrayDeque<>();
    private final ArrayDeque<Integer> horizontal = new ArrayDeque<>();
    private final ArrayDeque<int[]> lists = new ArrayDeque<>();

    ThemeTransition(View root) { visit(root,false); }

    private void visit(View v,boolean restore) {
        if (v==null || v.getVisibility()==View.GONE) return;
        if (v instanceof ListView) {
            ListView list=(ListView)v;
            if (!restore) {
                View top=list.getChildAt(0);
                lists.add(new int[]{list.getFirstVisiblePosition(),top==null?0:top.getTop()-list.getPaddingTop()});
            } else if (!lists.isEmpty()) {
                int[] pos=lists.remove();
                list.setSelectionFromTop(pos[0],pos[1]);
            }
            return;
        }
        if (v instanceof ScrollView || v instanceof HorizontalScrollView) {
            boolean x=v instanceof HorizontalScrollView;
            ArrayDeque<Integer> q=x?horizontal:vertical;
            if (!restore) q.add(x?v.getScrollX():v.getScrollY());
            else if (!q.isEmpty()) {
                int value=q.remove();
                v.post(()->v.scrollTo(x?value:0,x?0:value));
            }
        }
        if (v instanceof ViewGroup) {
            ViewGroup group=(ViewGroup)v;
            for(int i=0;i<group.getChildCount();i++) visit(group.getChildAt(i),restore);
        }
    }

    void restore(View root) {
        visit(root,true);
        fade(root);
    }

    static void fade(View view) {
        if (!ValueAnimator.areAnimatorsEnabled()) return;
        view.animate().cancel();
        view.setAlpha(.78f);
        view.animate().alpha(1f).setDuration(190).setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
    }
}
