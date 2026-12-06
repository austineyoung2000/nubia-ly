package com.elitedarkkaiser.nubialy.xposed;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.ViewParent;
import android.view.ViewTreeObserver;
import de.robv.android.xposed.XposedHelpers;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;

/** Optional compositor blur, confined to a visible notification's native background bounds. */
final class NotificationCardBlur {
    private static final class Entry {
        final WeakReference<Object> root;
        final WeakReference<Drawable> nativeBackground;
        final Drawable drawable;
        ViewTreeObserver observer;
        ViewTreeObserver.OnPreDrawListener preDraw;
        View.OnAttachStateChangeListener attach;
        Entry(Object root,Drawable nativeBackground,Drawable drawable) {
            this.root=new WeakReference<>(root);this.nativeBackground=new WeakReference<>(nativeBackground);this.drawable=drawable;
        }
    }
    private static final Map<View,Entry> entries=new WeakHashMap<>();
    private static int strength,attempted,created,drawn,unavailable,suspended;
    private static String last="off";
    private NotificationCardBlur() {}

    static void begin(int value) {
        if(value<0||value>100)throw new IllegalArgumentException();
        if(!end())throw new IllegalStateException("Notification blur cleanup incomplete");
        strength=value;attempted=created=drawn=unavailable=suspended=0;last=value==0?"off":"waiting for draw";
    }
    private static boolean fullyVisible(View view,Drawable background) {
        if(!view.isAttachedToWindow()||!view.isShown()||background.getAlpha()!=255)return false;
        View node=view;
        for(int depth=0;depth<64;depth++) {
            if(node.getAlpha()<0.999f)return false;
            ViewParent parent=node.getParent();
            if(!(parent instanceof View))break;
            node=(View)parent;
            if(depth==63)return false;
        }
        Rect bounds=background.getBounds();
        if(bounds.isEmpty())return false;
        Rect visible=new Rect();
        return view.getLocalVisibleRect(visible)&&visible.contains(bounds);
    }
    private static boolean blurPolicy(View view) {
        Object window=view.getContext().getSystemService("window");
        return window!=null&&Boolean.TRUE.equals(XposedHelpers.callMethod(window,"isCrossWindowBlurEnabled"));
    }
    private static void cornerRadii(Drawable blur,float[] corners) {
        if(corners==null||corners.length!=8)throw new IllegalArgumentException();
        for(float radius:corners)if(!Float.isFinite(radius)||radius<0)throw new IllegalArgumentException();
        try {
            // Eight-float API: TL, TR, BL, BR; each pair retains native x/y.
            XposedHelpers.callMethod(blur,"setCornerRadius",corners[0],corners[1],corners[2],corners[3],corners[6],corners[7],corners[4],corners[5]);
        } catch(NoSuchMethodError missing) {
            // AOSP versions with only four circular radii cannot represent ellipses.
            for(int i=0;i<8;i+=2)if(Math.abs(corners[i]-corners[i+1])>0.01f)throw new IllegalStateException("Elliptical blur corners unavailable");
            XposedHelpers.callMethod(blur,"setCornerRadius",corners[0],corners[2],corners[6],corners[4]);
        }
    }
    private static void watch(View view,Entry entry) {
        WeakReference<View> owner=new WeakReference<>(view);
        entry.attach=new View.OnAttachStateChangeListener(){
            @Override public void onViewAttachedToWindow(View ignored) {}
            @Override public void onViewDetachedFromWindow(View detached){release(detached);}
        };
        view.addOnAttachStateChangeListener(entry.attach);
        entry.observer=view.getViewTreeObserver();
        if(entry.observer==null||!entry.observer.isAlive())throw new IllegalStateException("View observer unavailable");
        entry.preDraw=()->{
            View current=owner.get();if(current==null)return true;
            try {
                Drawable nativeBackground=entry.nativeBackground.get();
                if(strength==0||!ClockColorBackend.authorized()||!NotificationBackend.eligible(current)
                        ||nativeBackground==null||XposedHelpers.getObjectField(current,"mBackground")!=nativeBackground
                        ||entry.root.get()!=XposedHelpers.callMethod(current,"getViewRootImpl")
                        ||!fullyVisible(current,nativeBackground)||!blurPolicy(current))release(current);
            }catch(Throwable failure){release(current);}
            return true;
        };
        entry.observer.addOnPreDrawListener(entry.preDraw);
    }
    static void draw(View view,Canvas canvas,Drawable background,float[] corners,int alpha,BooleanSupplier allowed) {
        if(strength==0)return;
        attempted++;
        Entry old=entries.get(view);
        Drawable fresh=null;
        String step="eligibility";
        try {
            if(!allowed.getAsBoolean()||!canvas.isHardwareAccelerated()||!fullyVisible(view,background)) {
                suspended++;last="not fully visible or hardware drawing unavailable";release(view);return;
            }
            step="window blur policy";
            if(!blurPolicy(view)) {
                suspended++;last="cross-window blur disabled";release(view);return;
            }
            step="view root";
            Object root=XposedHelpers.callMethod(view,"getViewRootImpl");
            if(root==null){unavailable++;last="view root unavailable";release(view);return;}
            if(old!=null&&(old.root.get()!=root||old.nativeBackground.get()!=background)){if(!release(view))return;old=null;}
            if(old==null) {
                step="create blur drawable";
                Object candidate=XposedHelpers.callMethod(root,"createBackgroundBlurDrawable");
                if(!(candidate instanceof Drawable))throw new IllegalStateException("Blur drawable unavailable");
                fresh=(Drawable)candidate;
                // BackgroundBlurDrawable normally uses SRC to punch a hole. Disable and
                // verify that mode before it can draw over other SystemUI content.
                fresh.setVisible(false,false);
                step="safe blur paint";
                Object field=XposedHelpers.getObjectField(fresh,"mPaint");
                if(!(field instanceof Paint))throw new IllegalStateException("Blur paint unavailable");
                Paint paint=(Paint)field;paint.setXfermode(null);
                if(paint.getXfermode()!=null)throw new IllegalStateException("Blur compositing unavailable");
                XposedHelpers.callMethod(fresh,"setColor",Color.TRANSPARENT);
                if(paint.getColor()!=Color.TRANSPARENT)throw new IllegalStateException("Blur color unavailable");
                fresh.setCallback(view);
                old=new Entry(root,background,fresh);entries.put(view,old);fresh=null;
                step="observe owner";
                watch(view,old);created++;
            }
            if(!allowed.getAsBoolean()){release(view);return;}
            Drawable blur=old.drawable;
            step="configure blur";
            XposedHelpers.callMethod(blur,"setBlurRadius",Math.max(1,Math.round(150f*strength/100f)));
            // updatePath() on AOSP blur drawables ignores bounds while invisible.
            blur.setAlpha(alpha);blur.setVisible(true,false);
            cornerRadii(blur,corners);
            blur.setBounds(background.getBounds());
            if(!allowed.getAsBoolean()){release(view);return;}
            step="draw blur";blur.draw(canvas);drawn++;last="drawn";
        } catch(Throwable failure) {
            Throwable cause=failure;for(int i=0;i<4&&cause.getCause()!=null&&cause.getCause()!=cause;i++)cause=cause.getCause();
            unavailable++;last=step+": "+cause.getClass().getSimpleName();
            if(fresh!=null)dispose(fresh);
            release(view);
        }
    }
    private static boolean dispose(Drawable blur) {
        boolean ok=true;
        try{blur.setVisible(false,false);}catch(Throwable failure){ok=false;}
        try{XposedHelpers.callMethod(blur,"setBlurRadius",0);}catch(Throwable failure){ok=false;}
        try{blur.setCallback(null);}catch(Throwable failure){ok=false;}
        return ok;
    }
    static boolean release(View view) {
        Entry entry=entries.get(view);if(entry==null)return true;
        if(!dispose(entry.drawable))return false;
        try{if(entry.preDraw!=null&&entry.observer!=null&&entry.observer.isAlive())entry.observer.removeOnPreDrawListener(entry.preDraw);}catch(Throwable failure){return false;}
        try{if(entry.attach!=null)view.removeOnAttachStateChangeListener(entry.attach);}catch(Throwable failure){return false;}
        entries.remove(view);view.invalidate();return true;
    }
    static boolean end() {
        strength=0;boolean ok=true;
        for(View view:new ArrayList<>(entries.keySet()))if(view!=null&&!release(view))ok=false;
        return ok&&entries.isEmpty();
    }
    static String status(){return "card blur="+strength+"%; attempts="+attempted+"; created="+created+"; drawn="+drawn+"; suspended="+suspended+"; unavailable="+unavailable+"; tracked="+entries.size()+"; last="+last+". ";}
}
