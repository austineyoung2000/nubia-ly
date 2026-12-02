package com.elitedarkkaiser.nubialy.xposed;

import android.graphics.Canvas;
import android.graphics.ColorMatrixColorFilter;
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
import java.util.Map;
import java.util.TreeMap;
import java.util.Locale;
import java.util.WeakHashMap;

/** Draw-scoped tint for the exact icon/label children of inspected Nubia QS tiles. */
final class QsContentTintBackend {
    private static XC_MethodHook.Unhook images, texts;
    private static final Set<View> seen=Collections.newSetFromMap(new WeakHashMap<>());
    private static int draws;
    // One bounded sample per state and content role; no tile names or text.
    private static final Map<String,String> samples=new TreeMap<>();
    private static final Map<String,Long> sampleTimes=new TreeMap<>();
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
                    if(view instanceof ImageView image && image.getImageTintList()!=null) {
                        int tint=image.getImageTintList().getColorForState(image.getDrawableState(),image.getImageTintList().getDefaultColor());
                        int nativeAlpha=(tint>>>24)&255;
                        if(nativeAlpha>0&&nativeAlpha<255) {
                            // Undo only the native tint's alpha, retaining the icon mask,
                            // antialiasing and any independent view/ancestor opacity.
                            float factor=255f/nativeAlpha;
                            paint.setColorFilter(new ColorMatrixColorFilter(new float[]{
                                0,0,0,0,(color>>16)&255, 0,0,0,0,(color>>8)&255,
                                0,0,0,0,color&255, 0,0,0,factor,0}));
                        } else paint.setColorFilter(new PorterDuffColorFilter(color,PorterDuff.Mode.SRC_IN));
                    } else paint.setColorFilter(new PorterDuffColorFilter(color,PorterDuff.Mode.SRC_IN));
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
                    if(XposedHelpers.callMethod(current,"getLabel")==child)return sample(child,tileState,1);
                    if(XposedHelpers.callMethod(current,"getSecondaryLabel")==child)return sample(child,tileState,2);
                } else if(child instanceof ImageView) {
                    Object icon=XposedHelpers.callMethod(current,"getIcon");
                    if(icon!=null&&XposedHelpers.callMethod(icon,"getIconView")==child)return sample(child,tileState,0);
                }
            } catch(Throwable ignored) { return 0; }
            return 0;
        }
        return 0;
    }
    private static int sample(View child,int tileState,int part) {
        int color=QsAppearanceBackend.contentColor(tileState,part);
        if(color==0)return 0;
        String key=(tileState==2?"active":"inactive")+"/"+(part==0?"icon":part==1?"primary":"secondary");
        long now=android.os.SystemClock.uptimeMillis();
        if(now-sampleTimes.getOrDefault(key,-1000L)<1000L)return color;
        sampleTimes.put(key,now);
        try {
            float alpha=1f;View current=child;int depth=0;
            while(current!=null&&depth++<16) {
                alpha*=current.getAlpha();
                current=current.getParent() instanceof View parent?parent:null;
            }
            String actual=child instanceof TextView text
                    ?String.format(Locale.ROOT," textColor=#%08X paintAlpha=%d",text.getCurrentTextColor(),text.getPaint().getAlpha())
                    :child instanceof ImageView image && image.getImageTintList()!=null
                    ?String.format(Locale.ROOT," imageTint=#%08X",image.getImageTintList().getColorForState(image.getDrawableState(),image.getImageTintList().getDefaultColor()))
                    :"";
            samples.put(key,
                    String.format(Locale.ROOT,"viewAlpha=%.3f ancestorProduct=%.3f%s",child.getAlpha(),alpha,actual));
        }catch(Throwable ignored) { /* Keep styling functional if a measurement is unavailable. */ }
        return color;
    }
    static void resetSamples(){samples.clear();sampleTimes.clear();}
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
    static String status(){StringBuilder out=new StringBuilder("QS content tint: ").append(state).append("; draw overrides=").append(draws).append("; observed views=").append(seen.size()).append(". Recent alpha samples (view chain, not final pixels): ");if(samples.isEmpty())return out.append("none.").toString();for(var sample:samples.entrySet())out.append(sample.getKey()).append(' ').append(sample.getValue()).append("; ");return out.toString();}
}
