package com.elitedarkkaiser.nubialy.xposed;

import android.graphics.Canvas;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.LayerDrawable;
import android.os.Looper;
import android.view.View;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedHelpers;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

/** Scales only the unlocked shade's vendor-supplied background mask at draw time. */
final class QsShadeMaskBackend {
 private static final String CONTAINER="com.android.systemui.shade.NotificationsQuickSettingsContainer";
 private static final String ROOT="com.android.systemui.shade.NotificationShadeWindowView";
 private static final String EXTRA="nubialy:shade-mask-layer";
 private static final Set<View> owners=Collections.newSetFromMap(new WeakHashMap<>());
 private static boolean ready;private static String message="Not installed";private static int observed,adjusted;
 private static boolean isClass(View v,String name){for(Class<?> c=v.getClass();c!=null;c=c.getSuperclass())if(c.getName().equals(name))return true;return false;}
 static void install(){
  try{
   XposedHelpers.findAndHookMethod(View.class,"drawBackground",Canvas.class,new XC_MethodHook(){
    @Override protected void beforeHookedMethod(MethodHookParam p){
     if(Looper.myLooper()!=Looper.getMainLooper()||!(p.thisObject instanceof View v)||!isClass(v,CONTAINER)||!v.isAttachedToWindow())return;
     View root=v.getRootView();if(root==null||!isClass(root,ROOT))return;
     Drawable bg=v.getBackground();if(!(bg instanceof BitmapDrawable)&&!(bg instanceof LayerDrawable))return;
     owners.add(v);observed++;
     int opacity=QsShadeBackend.maskOpacity();if(opacity>=100)return;
     Canvas c=(Canvas)p.args[0];Rect clip=new Rect();if(!c.getClipBounds(clip)||clip.isEmpty())return;
     int frame=c.saveLayerAlpha(new RectF(clip),Math.round(opacity*255f/100f));
     p.setObjectExtra(EXTRA,Integer.valueOf(frame));adjusted++;
    }
    @Override protected void afterHookedMethod(MethodHookParam p){Object frame=p.getObjectExtra(EXTRA);if(frame instanceof Integer n)((Canvas)p.args[0]).restoreToCount(n);}
   });ready=true;message="Ready";
  }catch(Throwable error){message="Unavailable: "+error.getClass().getSimpleName();}
 }
 static void invalidate(){for(View v:new ArrayList<>(owners))if(v!=null&&v.isAttachedToWindow())v.invalidate();}
 static String status(){return "Shade mask: "+message+"; observed draws="+observed+"; adjusted="+adjusted+"; tracked="+owners.size()+". ";}
}
