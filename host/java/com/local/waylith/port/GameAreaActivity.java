package com.local.waylith.port;

import android.app.Activity;
import android.graphics.*;
import android.hardware.display.DisplayManager;
import android.os.Build;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import static com.local.waylith.port.LauncherUi.*;

/** The editor always fills the physical display. Only the game window uses the saved bounds. */
public final class GameAreaActivity extends Activity {
    private GameArea area;
    private Palette pal;
    private Preview preview;
    private ScrollView controls;
    private TextView status;
    private final SeekBar[] bars=new SeekBar[4];
    private final TextView[] values=new TextView[4];
    private DisplayManager.DisplayListener rotation;
    private boolean selecting, testing;
    private int hits;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        pal=currentPalette(this);
        area=state==null ? GameArea.read(this) : GameArea.parse(state.getString("area"));
        if (GameArea.flipped(this)) area=area.flip();
        WindowManager.LayoutParams lp=getWindow().getAttributes();
        if (Build.VERSION.SDK_INT>=28) lp.layoutInDisplayCutoutMode=Build.VERSION.SDK_INT>=30 ?
            WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS :
            WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        getWindow().setAttributes(lp);
        immersive();
        FrameLayout root=new FrameLayout(this);
        preview=new Preview();
        root.addView(preview,new FrameLayout.LayoutParams(-1,-1));
        LinearLayout panel=new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackground(roundRect(this,pal.card | 0xff000000,pal.cardBorder,18));
        panel.setPadding(dp(this,16),dp(this,10),dp(this,16),dp(this,10));
        LinearLayout title=row(this);
        title.addView(text(this,"游戏显示区域",17,pal.label,true),new LinearLayout.LayoutParams(0,-2,1));
        title.addView(neutralButton(this,pal,"取消",v->finish()));
        title.addView(hGap(this,6));
        title.addView(primaryButton(this,pal,"保存",v->save()));
        panel.addView(title);
        status=text(this,"",12,pal.secondary,false);
        panel.addView(status);
        panel.addView(vGap(this,8));
        LinearLayout modes=row(this);
        action(modes,"手动框选",()->mode(true,false));
        action(modes,"全屏预览",()->mode(false,true));
        panel.addView(modes);
        panel.addView(vGap(this,6));
        LinearLayout presets=row(this);
        action(presets,"全屏",()->update(new GameArea(0,0)));
        action(presets,"小圆角",()->update(new GameArea(4,6)));
        action(presets,"大圆角",()->update(new GameArea(8,12)));
        panel.addView(presets);
        String[] names={"左","上","右","下"};
        for(int i=0;i<4;i++) {
            final int side=i;
            LinearLayout line=row(this);
            line.addView(text(this,names[i],13,pal.label,true));
            SeekBar bar=bars[i]=new SeekBar(this);
            bar.setContentDescription(names[i]+"边留白");
            bar.setMax(GameArea.HALF);
            bar.setProgressTintList(android.content.res.ColorStateList.valueOf(pal.accent));
            bar.setThumbTintList(android.content.res.ColorStateList.valueOf(pal.accent));
            line.addView(bar,new LinearLayout.LayoutParams(0,dp(this,36),1));
            values[i]=text(this,"",12,pal.accent,true);
            values[i].setGravity(Gravity.END);
            line.addView(values[i],new LinearLayout.LayoutParams(dp(this,66),-2));
            bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
                public void onProgressChanged(SeekBar b,int n,boolean user){ if(user) update(area.edge(side,n)); }
                public void onStartTrackingTouch(SeekBar b){}
                public void onStopTrackingTouch(SeekBar b){}
            });
            panel.addView(line);
        }
        panel.addView(text(this,"模拟画面 · 宽高最小为屏幕的一半，保存后下次启动游戏生效。",11.5f,pal.secondary,false));
        controls=new ScrollView(this);
        controls.addView(panel);
        root.addView(controls,new FrameLayout.LayoutParams(-2,-2,Gravity.CENTER));
        root.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{
            int width=Math.max(1,Math.min(dp(this,500),r-l-dp(this,64)));
            ViewGroup.LayoutParams params=controls.getLayoutParams();
            if(params.width!=width) { params.width=width; controls.setLayoutParams(params); }
            update(area);
        });
        setContentView(root);
        rotation=GameArea.watch(this,()->update(area.flip()));
        update(area);
        new Thread(()->{
            Bitmap art=loadThemeAssetBitmap(getApplicationContext(),"colony_camp.png",1280);
            runOnUiThread(()->{
                if (!isFinishing() && !isDestroyed()) { preview.art=art; preview.invalidate(); }
            });
        },"RegionPreview").start();
    }

    private void action(LinearLayout line,String label,Runnable click) {
        if(line.getChildCount()>0) line.addView(hGap(this,6));
        line.addView(tintedButton(this,pal,label,v->click.run()),new LinearLayout.LayoutParams(0,-2,1));
    }
    private void update(GameArea next) {
        area=next;
        int[] sides={area.left,area.top,area.right,area.bottom};
        for(int i=0;i<4;i++) {
            bars[i].setProgress(sides[i]);
            values[i].setText(GameArea.percent(sides[i]));
        }
        Rect b=preview.bounds();
        status.setText(b.width()+" × "+b.height()+" px   ·   "+area.summary());
        preview.invalidate();
    }
    private void mode(boolean edit,boolean test) {
        selecting=edit; testing=test; hits=0;
        controls.setVisibility(edit||test?View.GONE:View.VISIBLE);
        preview.invalidate();
        if(edit||test) Toast.makeText(this,edit?"全屏或框外拖动框选，拖角微调，框内平移。轻点返回设置。":
            "点四角测试触控，点中间返回设置。",Toast.LENGTH_SHORT).show();
    }
    @Override public void onBackPressed() {
        if(selecting||testing) mode(false,false); else super.onBackPressed();
    }
    private GameArea canonical() { return GameArea.flipped(this)?area.flip():area; }
    private void save() {
        String encoded=canonical().encode();
        LauncherBackend.setKv(LauncherBackend.uiConfigFile(this),GameArea.KEY,encoded);
        if(!encoded.equals(GameArea.read(this).encode())) {
            Toast.makeText(this,"保存失败，请检查存储空间",Toast.LENGTH_LONG).show();
            return;
        }
        Toast.makeText(this,"已保存 · "+area.summary(),Toast.LENGTH_SHORT).show();
        finish();
    }
    private void immersive() {
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE |
            View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN |
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
    }
    @Override public void onWindowFocusChanged(boolean focus) { super.onWindowFocusChanged(focus); if(focus) immersive(); }
    @Override protected void onSaveInstanceState(Bundle out) {
        out.putString("area",canonical().encode());
        super.onSaveInstanceState(out);
    }
    @Override protected void onDestroy() {
        if (rotation!=null) getSystemService(DisplayManager.class).unregisterDisplayListener(rotation);
        super.onDestroy();
    }

    private final class Preview extends View {
        final Paint brush=new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        final int slop=ViewConfiguration.get(GameAreaActivity.this).getScaledTouchSlop();
        Bitmap art;
        GameArea start;
        float downX,downY;
        int corner;
        boolean moved,drawNew;
        Preview() {
            super(GameAreaActivity.this);
            setClickable(true);
            setContentDescription("显示区域示意图，轻点返回调整面板");
            setOnClickListener(v->mode(false,false));
        }
        Rect bounds() {
            int w=getWidth(),h=getHeight();
            return new Rect(GameArea.pixels(area.left,w),GameArea.pixels(area.top,h),
                w-GameArea.pixels(area.right,w),h-GameArea.pixels(area.bottom,h));
        }
        private int px(int n) { return dp(getContext(),n); }
        @Override protected void onDraw(Canvas c) {
            c.drawColor(Color.BLACK);
            Rect box=bounds();
            if (box.isEmpty()) return;
            c.save();
            c.clipRect(box);
            c.drawColor(0xff18353e);
            if(art!=null) {
                float scale=Math.max(box.width()/(float)art.getWidth(),box.height()/(float)art.getHeight());
                float w=art.getWidth()*scale/2,h=art.getHeight()*scale/2;
                c.drawBitmap(art,null,new RectF(box.centerX()-w,box.centerY()-h,box.centerX()+w,box.centerY()+h),brush);
            }
            c.drawColor(0x44091924);
            brush.setStyle(Paint.Style.STROKE);
            brush.setStrokeWidth(px(2));
            brush.setColor(0xff85ffe0);
            c.drawRect(box,brush);
            if(selecting) {
                brush.setStrokeWidth(1);
                brush.setColor(0x99ffffff);
                for(int k=1;k<=2;k++) {
                    float x=box.left+box.width()*k/3f,y=box.top+box.height()*k/3f;
                    c.drawLine(x,box.top,x,box.bottom,brush);
                    c.drawLine(box.left,y,box.right,y,brush);
                }
            }
            brush.setStyle(Paint.Style.FILL);
            brush.setTextSize(px(14));
            brush.setTextAlign(Paint.Align.CENTER);
            for(int i=0;i<4;i++) {
                float x=i%2==0?box.left+px(22):box.right-px(22);
                float y=i<2?box.top+px(22):box.bottom-px(22);
                boolean hit=(hits & (1<<i))!=0;
                brush.setColor(hit?0xff007a5d:0xee142932);
                c.drawRoundRect(x-px(21),y-px(21),x+px(21),y+px(21),px(7),px(7),brush);
                brush.setColor(0xff9cffe4);
                c.drawText(hit?"✓":selecting?new String[]{"↖","↗","↙","↘"}[i]:String.valueOf(i+1),x,y+px(5),brush);
            }
            if (selecting||testing) {
                String label=box.width()+" × "+box.height()+" px"+(testing?"   ·   "+Integer.bitCount(hits)+"/4":"");
                float x=box.centerX(),y=box.centerY(),w=brush.measureText(label)/2+px(14);
                brush.setColor(0xcc0d212b);
                c.drawRoundRect(x-w,y-px(17),x+w,y+px(17),px(17),px(17),brush);
                brush.setColor(Color.WHITE); c.drawText(label,x,y+px(5),brush);
            }
            c.restore();
        }
        private int fraction(float v,int size) {
            return Math.round(Math.max(0,Math.min(1,v/Math.max(size,1)))*GameArea.UNIT);
        }
        @Override public boolean onTouchEvent(MotionEvent e) {
            if (!selecting && !testing) return false;
            int action=e.getActionMasked();
            if(action==MotionEvent.ACTION_DOWN) {
                start=area; moved=false; downX=e.getX(); downY=e.getY();
                Rect box=bounds();
                int x=downX<box.centerX()?0:1,y=downY<box.centerY()?0:2;
                corner=Math.abs(downX-(x==0?box.left:box.right))<px(52) &&
                    Math.abs(downY-(y==0?box.top:box.bottom))<px(52) ? x+y : -1;
                drawNew=area.full() || !box.contains((int)downX,(int)downY);
                return true;
            }
            if (start==null) return true;
            if (action==MotionEvent.ACTION_CANCEL || action==MotionEvent.ACTION_POINTER_DOWN) {
                update(start); start=null; return true;
            }
            moved |= Math.hypot(e.getX()-downX,e.getY()-downY)>slop;
            if (selecting && moved) {
                int x=fraction(downX,getWidth()),y=fraction(downY,getHeight());
                int u=fraction(e.getX(),getWidth()),v=fraction(e.getY(),getHeight());
                if(corner>=0) {
                    GameArea horizontal=corner%2==0?start.edge(0,start.left+u-x):start.edge(2,start.right+x-u);
                    update(corner<2?horizontal.edge(1,start.top+v-y):horizontal.edge(3,start.bottom+y-v));
                } else update(drawNew ? GameArea.select(x,y,u,v) : start.move(u-x,v-y));
            }
            if(action==MotionEvent.ACTION_UP) {
                if(!moved && testing && corner>=0 && bounds().contains((int)downX,(int)downY)) {
                    hits|=1<<corner; invalidate();
                } else if(!moved) performClick();
                start=null;
            }
            return true;
        }
    }
}
