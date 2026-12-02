package com.elitedarkkaiser.nubialy.xposed;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.os.Looper;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedHelpers;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

/** Draw-scoped tint for the exact icon/label children of inspected Nubia QS tiles. */
final class QsContentTintBackend {
    private static XC_MethodHook.Unhook images, texts;
    private static final Set<View> seen=Collections.newSetFromMap(new WeakHashMap<>());
    private static int draws;
    private static String state="not installed";
    private QsContentTintBackend() {}

    static void install() {
        if(images!=null||texts!=null)return;
        XC_MethodHook callback=new XC_MethodHook(1000) {
            @Override protected void beforeHookedMethod(MethodHookParam p) {
                if(Looper.myLooper()!=Looper.getMainLooper()||!(p.thisObject instanceof View view)
                        ||!view.isAttachedToWindow()||!QsAppearanceBackend.tintAllowed())return;
                try {
                    int color=colorFor(view);
                    if(color==0)return;
                    Canvas canvas=(Canvas)p.args[0];
                    Paint paint=new Paint();
                    paint.setColorFilter(new PorterDuffColorFilter(color,PorterDuff.Mode.SRC_IN));
                    int count=canvas.saveLayer(0,0,view.getWidth(),view.getHeight(),paint);
                    p.setObjectExtra("nubialy.qs.content.tint",count);
                    seen.add(view);draws++;
                } catch(Throwable ignored) { state="draw unavailable"; }
            }
            @Override protected void afterHookedMethod(MethodHookParam p) {
                Object count=p.getObjectExtra("nubialy.qs.content.tint");
                if(count instanceof Integer n)((Canvas)p.args[0]).restoreToCount(n);
            }
        };
        try {
            images=XposedHelpers.findAndHookMethod(ImageView.class,"onDraw",Canvas.class,callback);
            texts=XposedHelpers.findAndHookMethod(TextView.class,"onDraw",Canvas.class,callback);
            state="ready";
        } catch(Throwable unavailable) {
            if(images!=null)try{images.unhook();}catch(Throwable ignored){} images=null;
            if(texts!=null)try{texts.unhook();}catch(Throwable ignored){} texts=null;
            state="unavailable: "+unavailable.getClass().getSimpleName();
        }
    }
    private static int colorFor(View child) {
        View current=child;
        for(int depth=0;depth<16&&current.getParent() instanceof View parent;depth++) {
            current=parent;
            String name=current.getClass().getName();
            if(!name.equals("com.zte.qs.tileimpl.QSTileViewWide")
                    &&!name.equals("com.zte.qs.tileimpl.QSTileViewCircle"))continue;
            try {
                int tileState=((Number)XposedHelpers.callMethod(current,"getLastState")).intValue();
                if(tileState!=1&&tileState!=2)return 0;
                if(child instanceof TextView) {
                    if(XposedHelpers.callMethod(current,"getLabel")==child)return QsAppearanceBackend.contentColor(tileState,1);
                    if(XposedHelpers.callMethod(current,"getSecondaryLabel")==child)return QsAppearanceBackend.contentColor(tileState,2);
                } else if(child instanceof ImageView) {
                    Object icon=XposedHelpers.callMethod(current,"getIcon");
                    if(icon!=null&&XposedHelpers.callMethod(icon,"getIconView")==child)return QsAppearanceBackend.contentColor(tileState,0);
                }
            } catch(Throwable ignored) { return 0; }
            return 0;
        }
        return 0;
    }
    static void invalidateTile(View owner) {
        try {
            for(String getter:new String[]{"getLabel","getSecondaryLabel"}) {
                Object child=XposedHelpers.callMethod(owner,getter);
                if(child instanceof View v)v.invalidate();
            }
            Object icon=XposedHelpers.callMethod(owner,"getIcon");
            if(icon!=null) {Object child=XposedHelpers.callMethod(icon,"getIconView");if(child instanceof View v)v.invalidate();}
        } catch(Throwable ignored) { /* Unknown firmware retains native drawing. */ }
    }
    static void invalidate() {for(View v:new ArrayList<>(seen))if(v!=null)v.invalidate();}
    static String status(){return "QS content tint: "+state+"; draw overrides="+draws+"; observed views="+seen.size()+".";}
}
