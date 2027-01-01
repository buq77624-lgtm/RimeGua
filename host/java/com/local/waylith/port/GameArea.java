package com.local.waylith.port;

import android.app.Activity;
import android.content.Context;
import android.graphics.Point;
import android.graphics.Rect;
import android.hardware.display.DisplayManager;
import android.os.Build;
import android.view.Gravity;
import android.view.WindowManager;

/** Physical insets in ten-thousandths of the landscape display. Keep input window-local. */
final class GameArea {
    static final String KEY = "game_area_v1";
    static final int MAX = 24; // legacy symmetric half-percent settings
    static final int UNIT = 10000, HALF = UNIT / 2;
    final int left, top, right, bottom;

    GameArea(int x,int y) {
        this(50*clamp(x,0,MAX),50*clamp(y,0,MAX),50*clamp(x,0,MAX),50*clamp(y,0,MAX));
    }
    GameArea(int l,int t,int r,int b) {
        left=clamp(l,0,HALF);
        top=clamp(t,0,HALF);
        right=clamp(r,0,HALF-left);
        bottom=clamp(b,0,HALF-top);
    }
    private static int clamp(int i,int low,int high) { return Math.max(low,Math.min(i,high)); }
    static GameArea parse(String saved) {
        try {
            String[] s = saved == null ? new String[0] : saved.split(",",-1);
            if (s.length==2) return new GameArea(Integer.parseInt(s[0]),Integer.parseInt(s[1]));
            if (s.length==4) return new GameArea(Integer.parseInt(s[0]),Integer.parseInt(s[1]),
                    Integer.parseInt(s[2]),Integer.parseInt(s[3]));
        } catch (NumberFormatException ignored) {}
        return new GameArea(0,0);
    }
    static GameArea read(Context c) {
        return parse(LauncherBackend.getKv(LauncherBackend.uiConfigFile(c),KEY,"0,0"));
    }
    String encode() {
        if (left==right && top==bottom && left%50==0 && top%50==0 && left<=MAX*50 && top<=MAX*50)
            return left/50 + "," + top/50;
        return left+","+top+","+right+","+bottom;
    }
    boolean full() { return left+top+right+bottom==0; }
    String summary() {
        if (full()) return "全屏";
        return "宽 " + percent(UNIT-left-right) + " · 高 " + percent(UNIT-top-bottom);
    }
    static String percent(int v) {
        return java.math.BigDecimal.valueOf(v,2).stripTrailingZeros().toPlainString()+"%";
    }
    static int pixels(int v,int size) { return Math.round(v*(float)size/UNIT); }
    static int inner(int size,int steps) { return Math.max(1,size-2*pixels(clamp(steps,0,MAX)*50,size)); }
    GameArea flip() { return new GameArea(right,bottom,left,top); }
    GameArea edge(int index,int value) {
        switch(index) {
            case 0: return new GameArea(clamp(value,0,HALF-right),top,right,bottom);
            case 1: return new GameArea(left,clamp(value,0,HALF-bottom),right,bottom);
            case 2: return new GameArea(left,top,value,bottom);
            default:return new GameArea(left,top,right,value);
        }
    }
    GameArea move(int dx,int dy) {
        dx=clamp(dx,-left,right);
        dy=clamp(dy,-top,bottom);
        return new GameArea(left+dx,top+dy,right-dx,bottom-dy);
    }
    static GameArea select(int x,int y,int u,int v) {
        int w=clamp(Math.abs(u-x),HALF,UNIT), h=clamp(Math.abs(v-y),HALF,UNIT);
        int l=clamp(u<x ? x-w : x,0,UNIT-w), t=clamp(v<y ? y-h : y,0,UNIT-h);
        return new GameArea(l,t,UNIT-l-w,UNIT-t-h);
    }

    static boolean flipped(Activity a) { return a.getWindowManager().getDefaultDisplay().getRotation()>=2; }

    // A 180 degree turn need not trigger onConfigurationChanged.
    static DisplayManager.DisplayListener watch(Activity a,Runnable change) {
        DisplayManager.DisplayListener listener = new DisplayManager.DisplayListener() {
            boolean last=flipped(a);
            public void onDisplayAdded(int id) {}
            public void onDisplayRemoved(int id) {}
            public void onDisplayChanged(int id) {
                boolean now=flipped(a);
                if (last!=now) { last=now; change.run(); }
            }
        };
        a.getSystemService(DisplayManager.class).registerDisplayListener(listener,null);
        return listener;
    }

    void apply(Activity a) {
        int w,h;
        if (Build.VERSION.SDK_INT>=30) {
            Rect bounds=a.getWindowManager().getCurrentWindowMetrics().getBounds();
            w=bounds.width(); h=bounds.height();
        } else {
            Point size=new Point();
            a.getWindowManager().getDefaultDisplay().getRealSize(size);
            w=size.x; h=size.y;
        }
        if (w<h && !a.isInMultiWindowMode() &&
            a.getResources().getConfiguration().orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE) {
            int tmp=w; w=h; h=tmp;
        }
        GameArea g=flipped(a)?flip():this;
        WindowManager.LayoutParams lp=a.getWindow().getAttributes();
        lp.gravity=Gravity.LEFT|Gravity.TOP;
        lp.x=pixels(g.left,w);
        lp.y=pixels(g.top,h);
        lp.width=full() ? -1 : Math.max(1,w-lp.x-pixels(g.right,w));
        lp.height=full() ? -1 : Math.max(1,h-lp.y-pixels(g.bottom,h));
        if (!full()) { lp.flags|=WindowManager.LayoutParams.FLAG_DIM_BEHIND; lp.dimAmount=1f; }
        else lp.flags&=~WindowManager.LayoutParams.FLAG_DIM_BEHIND;
        a.getWindow().setAttributes(lp);
    }
}
