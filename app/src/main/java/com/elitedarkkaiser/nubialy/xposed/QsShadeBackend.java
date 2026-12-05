package com.elitedarkkaiser.nubialy.xposed;

import android.os.Looper;
import android.view.View;
import de.robv.android.xposed.*;
import java.lang.ref.WeakReference;
import java.lang.reflect.Method;

/** Adjust only the vendor transaction made for the unlocked notification shade. */
final class QsShadeBackend {
 private static final String SHADE="com.android.systemui.shade.NotificationShadeWindowView";
 private static final ThreadLocal<Boolean> inShade=new ThreadLocal<>();
 private static XC_MethodHook.Unhook outerHook, transactionHook, gradientHook, interactorHook;
 private static Method apply, shadeRequest;
 private static boolean ready, active, failed, restoring, pending;
 private static int blur=100, opacity=100, calls, changes, lastRadius, lastColor, gradientCalls, gradientChanges, lastGradientRadius, interactorCalls, interactorOverrides, interactorRadius;
 private static WeakReference<Object> lastOwner=new WeakReference<>(null), lastRoot=new WeakReference<>(null);
 private static WeakReference<Object> lastInteractor=new WeakReference<>(null);
 private static boolean useInteractor, interactorOpaque;
 private static int lastNativeRadius; private static boolean lastOpaque;
 private static String message="Not installed";
 private static boolean shadeRoot(Object root){
  try {Object v=XposedHelpers.callMethod(root,"getView"); if(!(v instanceof View view)||!view.isAttachedToWindow())return false;
   for(Class<?> c=view.getClass();c!=null;c=c.getSuperclass())if(c.getName().equals(SHADE))return true;
  }catch(Throwable ignored){}return false;
 }
 static void install(ClassLoader loader){
  try{
   Class<?> utils=XposedHelpers.findClass("com.android.systemui.statusbar.BlurUtils",loader);
   Class<?> root=XposedHelpers.findClass("android.view.ViewRootImpl",loader);
   Class<?> transaction=XposedHelpers.findClass("android.view.SurfaceControl$Transaction",loader);
   Class<?> surface=XposedHelpers.findClass("android.view.SurfaceControl",loader);
   apply=utils.getDeclaredMethod("applyBlur",root,int.class,boolean.class);apply.setAccessible(true);
   Method target=utils.getDeclaredMethod("setBackgroundBlurRadiusAndAlphaColor",transaction,surface,int.class,int.class);
   target.setAccessible(true);
   outerHook=XposedBridge.hookMethod(apply,new XC_MethodHook(){
    @Override protected void beforeHookedMethod(MethodHookParam p){
     inShade.remove();if(Looper.myLooper()!=Looper.getMainLooper()||!shadeRoot(p.args[0]))return;
     if(!restoring)useInteractor=false;
     lastOwner=new WeakReference<>(p.thisObject);lastRoot=new WeakReference<>(p.args[0]);
     lastNativeRadius=(Integer)p.args[1];lastOpaque=(Boolean)p.args[2];
     if(!restoring&&active&&ClockColorBackend.authorized()&&QsAppearanceBackend.unlockedShade())inShade.set(Boolean.TRUE);
    }
    @Override protected void afterHookedMethod(MethodHookParam p){inShade.remove();}
   });
   transactionHook=XposedBridge.hookMethod(target,new XC_MethodHook(){@Override protected void beforeHookedMethod(MethodHookParam p){
    if(!Boolean.TRUE.equals(inShade.get())||!active||!ClockColorBackend.authorized())return;
    int radius=(Integer)p.args[2], color=(Integer)p.args[3];calls++;lastRadius=radius;lastColor=color;
    p.args[2]=scale(radius,blur);p.args[3]=(color&0x00ffffff)|(scale(color>>>24,opacity)<<24);changes++;
   }});
   Class<?> builder=XposedHelpers.findClass("android.view.SyncRtSurfaceTransactionApplier$SurfaceParams$Builder",loader);
   Method gradient=builder.getDeclaredMethod("withBackgroundBlur",int.class);
   gradientHook=XposedBridge.hookMethod(gradient,new XC_MethodHook(){@Override protected void beforeHookedMethod(MethodHookParam p){
    if(!Boolean.TRUE.equals(inShade.get())||!active||!ClockColorBackend.authorized())return;
    int radius=(Integer)p.args[0];gradientCalls++;lastGradientRadius=radius;
    p.args[0]=scale(radius,blur);gradientChanges++;
   }});
   try {
    Class<?> interactor=XposedHelpers.findClass("com.android.systemui.window.domain.interactor.WindowRootViewBlurInteractor",loader);
    shadeRequest=interactor.getDeclaredMethod("requestBlurForShade",int.class,boolean.class);shadeRequest.setAccessible(true);
    interactorHook=XposedBridge.hookMethod(shadeRequest,new XC_MethodHook(){@Override protected void beforeHookedMethod(MethodHookParam p){
     if(Looper.myLooper()!=Looper.getMainLooper()||!QsAppearanceBackend.unlockedShade())return;
     if(!restoring){useInteractor=true;lastInteractor=new WeakReference<>(p.thisObject);interactorRadius=(Integer)p.args[0];interactorOpaque=(Boolean)p.args[1];interactorCalls++;}
     if(!restoring&&active&&ClockColorBackend.authorized()){p.args[0]=scale((Integer)p.args[0],blur);interactorOverrides++;}
    }});
   } catch(Throwable ignored) { shadeRequest=null; }
   ready=true;message="Ready";QsShadeMaskBackend.install();
  }catch(Throwable e){if(outerHook!=null)outerHook.unhook();if(transactionHook!=null)transactionHook.unhook();if(gradientHook!=null)gradientHook.unhook();failed=true;message="Unavailable: "+e.getClass().getSimpleName();}
 }
 static int scale(int value,int percent){return (int)(((long)value*percent+50)/100);}
 static void begin(int newBlur,int newOpacity){
  if(!end())throw new IllegalStateException("Shade restoration pending");
  if(newBlur==100&&newOpacity==100)return;
  if(!ready||failed)throw new IllegalStateException(message);
  blur=newBlur;opacity=newOpacity;active=true;
  if(!reapply(false)){active=false;throw new IllegalStateException("Shade refresh failed");}
  QsShadeMaskBackend.invalidate();
 }
 private static boolean reapply(boolean stock){
  Object interactor=lastInteractor.get();
  if(useInteractor&&shadeRequest!=null&&interactor!=null&&QsAppearanceBackend.unlockedShade()){
   try{restoring=stock;shadeRequest.invoke(interactor,interactorRadius,interactorOpaque);return true;}
   catch(Throwable e){message="Shade refresh failed: "+e.getClass().getSimpleName();return false;}
   finally{restoring=false;}
  }
  Object owner=lastOwner.get(),root=lastRoot.get();
  if(owner==null||root==null||!shadeRoot(root))return true;
  try{restoring=stock;apply.invoke(owner,root,lastNativeRadius,lastOpaque);return true;}
  catch(Throwable e){message="Shade refresh failed: "+e.getClass().getSimpleName();return false;}
  finally{restoring=false;}
 }
 static int maskOpacity(){return active&&!restoring&&ClockColorBackend.authorized()&&QsAppearanceBackend.unlockedShade()?opacity:100;}
 static boolean end(){pending|=active;active=false;boolean ok=!pending||reapply(true);if(ok){pending=false;blur=opacity=100;}QsShadeMaskBackend.invalidate();return ok;}
 static String status(){return "Shade controls: "+message+"; active="+active+"; blur="+blur+"%; tint opacity="+opacity+"%; transactions="+calls+"; overrides="+changes+"; last native radius="+lastRadius+"; native color="+String.format(java.util.Locale.ROOT,"#%08X",lastColor)+"; gradient calls="+gradientCalls+"; gradient overrides="+gradientChanges+"; last gradient radius="+lastGradientRadius+"; interactor available="+(shadeRequest!=null)+"; interactor calls="+interactorCalls+"; interactor overrides="+interactorOverrides+"; interactor native radius="+interactorRadius+"; restore pending="+pending+". "+QsShadeMaskBackend.status();}
}

