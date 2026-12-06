package com.elitedarkkaiser.nubialy.xposed;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Looper;
import android.view.*;
import com.elitedarkkaiser.nubialy.NotificationEffects;
import com.elitedarkkaiser.nubialy.NotificationControls;
import com.elitedarkkaiser.nubialy.QsGlassRenderer;
import com.elitedarkkaiser.nubialy.QsNeonRenderer;
import com.elitedarkkaiser.nubialy.SurfaceStyle.Palette;
import de.robv.android.xposed.*;
import java.util.*;
/** Exact native card-background pass, beneath notification content and its interactions. */
final class NotificationBackend {
    private static final String BACKGROUND="com.android.systemui.statusbar.notification.row.NotificationBackgroundView",ROW="com.android.systemui.statusbar.notification.row.ExpandableNotificationRow",BASE="com.android.systemui.statusbar.notification.row.ActivatableNotificationView";
    private static final Map<View,Boolean> observed=new WeakHashMap<>();
    private static Class<?> background;private static XC_MethodHook.Unhook hook,drawObserver;private static boolean ready,active,failed;private static long generation;private static int selection,appearance,draws;private static String message="not initialized";
    private static int onDrawSeen,hookSeen,offMain,ineligible,wrongDrawable,invalidRadii,emptyBounds,renderRejected,renderErrors;
    private static boolean observerReady;
    private static boolean main(){return Looper.myLooper()==Looper.getMainLooper();}
    static void install(ClassLoader loader){try{background=XposedHelpers.findClass(BACKGROUND,loader);Class<?> base=XposedHelpers.findClass(BASE,loader),row=XposedHelpers.findClass(ROW,loader);
        if(background.getSuperclass()!=View.class||!base.isAssignableFrom(row)||base.getDeclaredField("mBackgroundNormal").getType()!=background||background.getDeclaredField("mBackground").getType()!=Drawable.class||background.getDeclaredField("mCornerRadii").getType()!=float[].class)throw new IllegalStateException("Notification signatures");
        background.getDeclaredMethod("draw",Canvas.class,Drawable.class);ready=true;message="ready";
        try {drawObserver=XposedBridge.hookMethod(background.getDeclaredMethod("onDraw",Canvas.class),new XC_MethodHook(){@Override protected void beforeHookedMethod(MethodHookParam p){if(active&&main()&&p.thisObject instanceof View)onDrawSeen++;}});observerReady=true;}catch(Throwable ignored){observerReady=false;}
    }catch(Throwable unavailable){message="source unavailable: "+unavailable.getClass().getSimpleName();}}
    static void observe(View view){if(main()&&view.getClass().getName().equals(BACKGROUND)){observed.put(view,true);if(active&&eligible(view))view.invalidate();}}
    static void release(View view){observed.remove(view);if(!NotificationCardBlur.release(view))failed=true;}
    static boolean eligible(View view){if(view==null||!view.isAttachedToWindow()||!view.getClass().getName().equals(BACKGROUND))return false;ViewParent parent=view.getParent();
        for(int depth=0;depth<12&&parent instanceof View owner;depth++,parent=owner.getParent())if(owner.getClass().getName().equals(ROW))try{return XposedHelpers.getObjectField(owner,"mBackgroundNormal")==view;}catch(Throwable unavailable){return false;}return false;
    }
    static void begin(int style){begin(style,0);}
    static void begin(int style,int controls){begin(style,controls,0,0,0);}
    static void begin(int style,int controls,int first,int second,int mode){begin(style,controls,first,second,mode,30,60,20,55,35,30,0);}
    static void begin(int style,int controls,Palette palette){begin(style,controls,palette.notificationFirst(),palette.notificationSecond(),palette.notificationMode(),palette.notificationEffectOpacity(),palette.notificationGlowIntensity(),palette.notificationGlassTint(),palette.notificationGlassHighlight(),palette.notificationGlassReflection(),palette.notificationGlassDepth(),palette.notificationGlassBlur());}
    private static void begin(int style,int controls,int first,int second,int mode,int effectOpacity,int glowIntensity,int glassTint,int glassHighlight,int glassReflection,int glassDepth,int glassBlur){if(mode<0||mode>3)throw new IllegalArgumentException();if(!NotificationControls.valid(controls))throw new IllegalArgumentException();appearance=controls;if(style<0||style>8||!main())throw new IllegalArgumentException();if(!end())throw new IllegalStateException("Notification cleanup incomplete");selection=style;draws=0;onDrawSeen=hookSeen=offMain=ineligible=wrongDrawable=invalidRadii=emptyBounds=renderRejected=renderErrors=0;if(style==0&&appearance==0&&mode==0)return;if(!ready||failed)throw new IllegalStateException(message);final long ticket=++generation;
        if(style>=6){NotificationCustomBackend.begin(background,style,controls,first,second,effectOpacity,glowIntensity,glassTint,glassHighlight,glassReflection,glassDepth,glassBlur);active=true;invalidate();return;}
        try{hook=XposedBridge.hookMethod(background.getDeclaredMethod("draw",Canvas.class,Drawable.class),new XC_MethodHook(){@Override protected void beforeHookedMethod(MethodHookParam p){
            if(!active||failed)return;hookSeen++;
            if(!main()){offMain++;return;}
            if(!(p.thisObject instanceof View view)||!eligible(view)){ineligible++;return;}
            observed.put(view,true);boolean nativeDrawn=false;
            try{if(p.args[1]==null||XposedHelpers.getObjectField(view,"mBackground")!=p.args[1]||!(p.args[1] instanceof Drawable nativeBg)){wrongDrawable++;return;}
                Canvas canvas=(Canvas)p.args[0];int opacity=NotificationControls.opacity(appearance);int saved=canvas.saveLayerAlpha(0,0,view.getWidth(),view.getHeight(),opacity==0?255:opacity*255/100);
                try{XposedBridge.invokeOriginalMethod(p.method,p.thisObject,p.args);nativeDrawn=true;
                    if(active&&!failed&&generation==ticket&&eligible(view)){
                        RectF bounds=new RectF(nativeBg.getBounds());float[] radii=(float[])XposedHelpers.getObjectField(view,"mCornerRadii");
                        if(mode!=0)NotificationEffects.color(canvas,bounds,radii,first,second,mode);
                        if(NotificationEffects.draw(style,canvas,bounds,radii,view.getResources().getDisplayMetrics().density,()->active&&!failed&&generation==ticket&&eligible(view)&&XposedHelpers.getObjectField(view,"mBackground")==nativeBg,()->{}))draws++;
                        int radius=NotificationControls.radius(appearance);if(radius!=0&&!bounds.isEmpty()){
                            Path path=new Path();path.addRoundRect(bounds,radius*view.getResources().getDisplayMetrics().density,radius*view.getResources().getDisplayMetrics().density,Path.Direction.CW);
                            int clip=canvas.save();try{canvas.clipOutPath(path);canvas.drawColor(Color.TRANSPARENT,PorterDuff.Mode.CLEAR);}finally{canvas.restoreToCount(clip);}
                        }
                    }
                }finally{canvas.restoreToCount(saved);}
                p.setResult(null);
            }catch(Throwable unavailable){renderErrors++;failed=true;invalidate();if(nativeDrawn)p.setResult(null);}
        }});active=true;invalidate();}catch(Throwable unavailable){failed=true;end();throw new IllegalStateException("Notification styling unavailable",unavailable);}
    }
    private static void invalidate(){for(View view:new ArrayList<>(observed.keySet()))try{if(eligible(view))view.invalidate();}catch(Throwable unavailable){failed=true;}}
    static boolean end(){generation++;active=false;invalidate();boolean customOk=NotificationCustomBackend.end();if(hook!=null)try{hook.unhook();hook=null;}catch(Throwable unavailable){failed=true;}return hook==null&&customOk;}
    static boolean healthy(){return !failed&&NotificationCustomBackend.healthy();}
    static String status(){return "Notification style: "+selection+"; observed backgrounds: "+observed.size()+"; decorated draws: "+(draws+NotificationCustomBackend.draws())+"; "+NotificationCustomBackend.status()+"draw hooks="+hookSeen+"; onDraw="+(observerReady?Integer.toString(onDrawSeen):"unavailable")+"; off-main="+offMain+"; ineligible="+ineligible+"; wrong drawable="+wrongDrawable+"; invalid radii="+invalidRadii+"; empty bounds="+emptyBounds+"; renderer rejected="+renderRejected+"; errors="+renderErrors+"; "+message+(failed?"; styling stopped.":".");}
}
