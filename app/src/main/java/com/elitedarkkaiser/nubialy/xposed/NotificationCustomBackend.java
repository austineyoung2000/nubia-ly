package com.elitedarkkaiser.nubialy.xposed;

import android.graphics.Canvas;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Looper;
import android.view.View;
import android.view.ViewParent;
import com.elitedarkkaiser.nubialy.NotificationControls;
import com.elitedarkkaiser.nubialy.QsGlassRenderer;
import com.elitedarkkaiser.nubialy.QsNeonRenderer;
import de.robv.android.xposed.*;
import java.lang.reflect.Method;
import java.util.*;

/** Scopes custom rendering to the drawable call inside the native card onDraw. */
final class NotificationCustomBackend {
 private static final String PREVIOUS="nubialy:notification-previous";
 private static final ThreadLocal<Scope> scope=new ThreadLocal<>();
 private static final Map<Method,XC_MethodHook.Unhook> drawableHooks=new HashMap<>();
 private static XC_MethodHook.Unhook onDrawHook;
 private static boolean active,failed;private static long generation;private static int visits,drawableCalls,draws,invalid,exceptions;
 private static String glassApplied="none",glassSample="none";
 private static boolean visibleSample;
 private record Scope(View view,Drawable drawable,Canvas canvas,long ticket){}
 /** Metadata only: no text, notification identity, image, or captured pixels. */
 private static void sampleGlass(View view,Drawable background,Canvas canvas){
  try{
   float treeAlpha=1f;View node=view;int depth=0;boolean visible=true;
   while(node!=null&&depth++<64){treeAlpha*=node.getAlpha();if(node.getVisibility()!=View.VISIBLE)visible=false;ViewParent parent=node.getParent();node=parent instanceof View?(View)parent:null;}
   Rect bounds=background.getBounds(),clip=new Rect(),local=new Rect();
   boolean hasClip=canvas.getClipBounds(clip)&&!clip.isEmpty();
   boolean hasLocal=view.getLocalVisibleRect(local)&&!local.isEmpty();
   int left=Math.max(bounds.left,Math.max(clip.left,local.left)),top=Math.max(bounds.top,Math.max(clip.top,local.top));
   int right=Math.min(bounds.right,Math.min(clip.right,local.right)),bottom=Math.min(bounds.bottom,Math.min(clip.bottom,local.bottom));
   visible&=depth<=64&&view.isShown()&&treeAlpha>0.001f&&hasClip&&hasLocal&&left<right&&top<bottom;
   if(!visible&&visibleSample)return;
   int night=view.getResources().getConfiguration().uiMode&0x30;
   String mode=night==0x20?"night":night==0x10?"day":"unknown";
   String size=bounds.left+","+bounds.top+","+bounds.right+","+bounds.bottom;
   String clipped=hasClip?clip.left+","+clip.top+","+clip.right+","+clip.bottom:"empty";
   String alternate="unavailable";try{Object other=XposedHelpers.getObjectField(view,"mBackgroundBlurDrawable");alternate=other==null?"none":other.getClass().getSimpleName();}catch(Throwable ignored){}
   glassSample=String.format(Locale.ROOT,"mode=%s; drawable=%s; alternate blur drawable=%s; native alpha=%d; view alpha=%.3f; tree alpha=%.3f; shown=%s; bounds=%s; clip=%s; hardware=%s",mode,background.getClass().getSimpleName(),alternate,background.getAlpha(),view.getAlpha(),treeAlpha,visible,size,clipped,canvas.isHardwareAccelerated());
   if(visible)visibleSample=true;
  }catch(Throwable ignored){if(!visibleSample)glassSample="unavailable";}
 }
 static void begin(Class<?> background,int style,int controls,int first,int second,int opacity,int glow,int tint,int highlight,int reflection,int depth){begin(background,style,controls,first,second,opacity,glow,tint,highlight,reflection,depth,0);}
 static void begin(Class<?> background,int style,int controls,int first,int second,int opacity,int glow,int tint,int highlight,int reflection,int depth,int blur){
  if(!end())throw new IllegalStateException("Custom notification cleanup incomplete");
  NotificationCardBlur.begin(style==8?blur:0);
  visits=drawableCalls=draws=invalid=exceptions=0;
  int cardOpacity=NotificationControls.opacity(controls);
  glassApplied=style==8?String.format(Locale.ROOT,"fill=%d%%; tint=%d%%; highlight=%d%%; reflection=%d%%; depth=%d%%; card opacity=%s; first=%s",opacity,tint,highlight,reflection,depth,cardOpacity==0?"stock":cardOpacity+"%",first==0?"native":String.format(Locale.ROOT,"#%08X",first)):"none";
  glassSample="none";visibleSample=false;
  final long ticket=++generation;
  try{onDrawHook=XposedBridge.hookMethod(background.getDeclaredMethod("onDraw",Canvas.class),new XC_MethodHook(){
   @Override protected void beforeHookedMethod(MethodHookParam p){
    p.setObjectExtra(PREVIOUS,scope.get());scope.remove();
    if(!active||failed||Looper.myLooper()!=Looper.getMainLooper()||!(p.thisObject instanceof View view))return;
    if(!NotificationBackend.eligible(view)){NotificationCardBlur.release(view);return;}
    visits++;
    try{Object candidate=XposedHelpers.getObjectField(view,"mBackground");if(!(candidate instanceof Drawable drawable)||!(p.args[0] instanceof Canvas canvas)){NotificationCardBlur.release(view);return;}
     Method method=findDraw(drawable.getClass());if(method==null){NotificationCardBlur.release(view);return;}
     if(!drawableHooks.containsKey(method))drawableHooks.put(method,XposedBridge.hookMethod(method,new XC_MethodHook(){
      @Override protected void beforeHookedMethod(MethodHookParam d){
       Scope current=scope.get();if(current==null||!active||failed||current.ticket()!=generation||d.thisObject!=current.drawable()||d.args[0]!=current.canvas()||!NotificationBackend.eligible(current.view()))return;
       drawableCalls++;
       try{
        Drawable nativeBg=current.drawable();RectF bounds=new RectF(nativeBg.getBounds());Object values=XposedHelpers.getObjectField(current.view(),"mCornerRadii");
        if(bounds.isEmpty()||!(values instanceof float[] corners)||corners.length!=8){NotificationCardBlur.release(current.view());invalid++;return;}
        float density=current.view().getResources().getDisplayMetrics().density;if(!Float.isFinite(density)||density<=0){NotificationCardBlur.release(current.view());invalid++;return;}
        float[] radii=corners.clone();int radius=NotificationControls.radius(controls);if(radius!=0)Arrays.fill(radii,radius*density);
        GradientDrawable proxy=new GradientDrawable();proxy.setShape(GradientDrawable.RECTANGLE);proxy.setBounds(nativeBg.getBounds());proxy.setCornerRadii(radii);
        int a=first==0?0xff9b83d6:first,b=style==7?(second==0?0xff4c9ac7:second):a;proxy.setColor(a);
        java.util.function.BooleanSupplier allowed=()->active&&!failed&&current.ticket()==generation&&NotificationBackend.eligible(current.view())&&XposedHelpers.getObjectField(current.view(),"mBackground")==nativeBg;
        if(!allowed.getAsBoolean()){NotificationCardBlur.release(current.view());return;}
        // Let the real drawable register its native blur and geometry while suppressing its visible fill.
        int nativeLayer=current.canvas().saveLayerAlpha(bounds,0);
        try{XposedBridge.invokeOriginalMethod(d.method,d.thisObject,d.args);}finally{current.canvas().restoreToCount(nativeLayer);}
        int visible=NotificationControls.opacity(controls);
        if(style==8)NotificationCardBlur.draw(current.view(),current.canvas(),nativeBg,radii,visible==0?255:visible*255/100,allowed);
        int layer=current.canvas().saveLayerAlpha(bounds,visible==0?255:visible*255/100);
        boolean rendered;
        try{rendered=style==8?QsGlassRenderer.drawNotification(current.canvas(),proxy,density,opacity,tint,highlight,reflection,depth,allowed):QsNeonRenderer.draw(current.canvas(),proxy,density,a,b,glow,opacity,allowed,()->QsNeonRenderer.drawFill(current.canvas(),proxy,a,b));}finally{current.canvas().restoreToCount(layer);}
        if(rendered){draws++;if(style==8&&(draws==1||draws%16==0||!visibleSample))sampleGlass(current.view(),nativeBg,current.canvas());d.setResult(null);}else NotificationCardBlur.release(current.view());
       }catch(Throwable failure){NotificationCardBlur.release(current.view());exceptions++;/* fall through to native drawing */}
      }
     }));
     scope.set(new Scope(view,drawable,canvas,ticket));
    }catch(Throwable failure){exceptions++;}
   }
   @Override protected void afterHookedMethod(MethodHookParam p){Object previous=p.getObjectExtra(PREVIOUS);if(previous instanceof Scope saved)scope.set(saved);else scope.remove();}
  });active=true;}catch(Throwable failure){failed=true;end();throw new IllegalStateException("Custom notification styling unavailable",failure);}
 }
 private static Method findDraw(Class<?> type){for(Class<?> c=type;c!=null;c=c.getSuperclass())try{Method m=c.getDeclaredMethod("draw",Canvas.class);m.setAccessible(true);return m;}catch(NoSuchMethodException ignored){}return null;}
 static boolean end(){generation++;active=false;scope.remove();boolean ok=NotificationCardBlur.end();if(onDrawHook!=null)try{onDrawHook.unhook();onDrawHook=null;}catch(Throwable e){ok=false;}for(var hook:new ArrayList<>(drawableHooks.values()))try{hook.unhook();}catch(Throwable e){ok=false;}if(ok)drawableHooks.clear();return ok;}
 static boolean healthy(){return !failed;}
 static int draws(){return draws;}
 static String status(){return "custom onDraw="+visits+"; drawable calls="+drawableCalls+"; decorated="+draws+"; invalid geometry="+invalid+"; errors="+exceptions+". Glass applied: "+glassApplied+". Glass sample (view chain, not final pixels): "+glassSample+". "+NotificationCardBlur.status();}
}
