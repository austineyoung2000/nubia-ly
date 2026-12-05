package com.elitedarkkaiser.nubialy.xposed;
import android.content.Context;
import android.graphics.*;
import android.net.Uri;
import android.os.*;
import android.view.*;
import com.elitedarkkaiser.nubialy.*;
import com.elitedarkkaiser.nubialy.SurfaceStyle.QsTheme;
import de.robv.android.xposed.*;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.util.*;
/** Scoped return-value colors and a non-interactive draw layer. Native view state stays untouched. */
final class QsAppearanceBackend {
 private static final String ROOT="com.zte.mifavor.qs.MfvQSContainerImpl";
 private static final List<XC_MethodHook.Unhook> hooks=new ArrayList<>();
 private static final Set<View> roots=Collections.newSetFromMap(new WeakHashMap<>());
 private static final Set<View> dismissing=Collections.newSetFromMap(new WeakHashMap<>());
 private static final Map<View,java.lang.ref.WeakReference<Object>> stateControllers=new WeakHashMap<>();
 private static final Set<View> expandedQs=Collections.newSetFromMap(new WeakHashMap<>());
 private static final Map<View,Integer> shadeStates=new WeakHashMap<>();
 private static final Map<View,Float> qsFractions=new WeakHashMap<>();
 private static final Map<View,Float> panelFractions=new WeakHashMap<>();
 private static final Set<View> tiles=Collections.newSetFromMap(new WeakHashMap<>());
 private static final Map<View,Integer> tileStates=new WeakHashMap<>();private static long generation;
 private static boolean attempted,ready,active,failed,restorePending;private static QsTheme theme=QsTheme.STOCK;
 private static volatile Bitmap image;private static volatile String imageHash="";private static volatile long imageGeneration;
 private static String message="Not installed";private static int draws;
 // Fixed method/state keys only; never record tile names or notification content.
 private static final Map<String,Integer> colorCalls=new TreeMap<>(),colorOverrides=new TreeMap<>();
 private static final Map<String,String> colorResults=new TreeMap<>();
 private static void recordColor(String name,int state,Object nativeValue,int selected){if(!active||state<0||state>2)return;String key=name+":"+state;colorCalls.put(key,colorCalls.getOrDefault(key,0)+1);if(selected!=0)colorOverrides.put(key,colorOverrides.getOrDefault(key,0)+1);if(nativeValue instanceof Integer n)colorResults.put(key,String.format(java.util.Locale.ROOT,"native=#%08X returned=#%08X",n,selected==0?n:selected));}
 static void install(ClassLoader loader){if(attempted)return;attempted=true;try{
  Class<?> root=XposedHelpers.findClass(ROOT,loader);if(root.getSuperclass()!=android.widget.FrameLayout.class||root.getDeclaredMethod("getShowQsPanel").getReturnType()!=boolean.class)throw new IllegalStateException("QS container signature");
  root.getDeclaredField("mHeader");root.getDeclaredField("brightnessView");root.getDeclaredMethod("setExpansion",float.class);
  // Panel fraction is distinct from QS expansion: compact QS can be visible at expansion zero.
  Class<?> fragment=XposedHelpers.findClass("com.zte.mifavor.qs.MfvQSFragment",loader);
  java.lang.reflect.Field container=fragment.getDeclaredField("qsContainer");container.setAccessible(true);
  java.lang.reflect.Field stateController=fragment.getDeclaredField("statusBarStateController");stateController.setAccessible(true);
  Class<?> stateApi=XposedHelpers.findClass("com.android.systemui.plugins.statusbar.StatusBarStateController",loader);
  if(stateApi.getDeclaredMethod("getState").getReturnType()!=int.class||stateApi.getDeclaredMethod("isDozing").getReturnType()!=boolean.class)throw new IllegalStateException("QS state controller signature");
  hooks.add(XposedBridge.hookMethod(fragment.getDeclaredMethod("onStateChanged",int.class),new XC_MethodHook(){@Override protected void beforeHookedMethod(MethodHookParam p)throws Throwable{
   if(Looper.myLooper()!=Looper.getMainLooper())return;
   Object target=container.get(p.thisObject);if(target instanceof View v&&v.getClass().getName().equals(ROOT)){
    stateControllers.put(v,new java.lang.ref.WeakReference<>(stateController.get(p.thisObject)));
    // Preserve a deliberate QS opening across KEYGUARD -> SHADE_LOCKED.
    int next=(Integer)p.args[0],previous=shadeStates.getOrDefault(v,0);shadeStates.put(v,next);
    if((next==0)!=(previous==0)||next<0||next>2){panelFractions.remove(v);qsFractions.remove(v);expandedQs.remove(v);}
    roots.add(v);v.invalidate();
   }
  }}));
  Class<?> stateImpl=XposedHelpers.findClass("com.android.systemui.statusbar.StatusBarStateControllerImpl",loader);
  hooks.add(XposedBridge.hookMethod(stateImpl.getDeclaredMethod("setIsDozing",boolean.class),new XC_MethodHook(){@Override protected void beforeHookedMethod(MethodHookParam p){
   if(Looper.myLooper()!=Looper.getMainLooper())return;
   // Discard expansion across AOD entry/exit even if no QS expansion callback follows.
   for(var entry:new ArrayList<>(stateControllers.entrySet()))if(entry.getKey()!=null&&entry.getValue().get()==p.thisObject){panelFractions.remove(entry.getKey());qsFractions.remove(entry.getKey());expandedQs.remove(entry.getKey());entry.getKey().invalidate();}
  }}));
  // setExpanded is the native QS-open request; panel fraction alone is also 1 on idle keyguard.
  hooks.add(XposedBridge.hookMethod(fragment.getDeclaredMethod("setExpanded",boolean.class),new XC_MethodHook(){@Override protected void beforeHookedMethod(MethodHookParam p)throws Throwable{
   if(Looper.myLooper()!=Looper.getMainLooper())return;
   Object target=container.get(p.thisObject);if(!(target instanceof View v)||!v.getClass().getName().equals(ROOT))return;
   if(Boolean.TRUE.equals(p.args[0]))expandedQs.add(v);else expandedQs.remove(v);
   roots.add(v);v.invalidate();
  }}));
  hooks.add(XposedBridge.hookMethod(fragment.getDeclaredMethod("setQsExpansion",float.class,float.class,float.class,float.class),new XC_MethodHook(){@Override protected void beforeHookedMethod(MethodHookParam p)throws Throwable{
   if(Looper.myLooper()!=Looper.getMainLooper())return;
   Object target=container.get(p.thisObject);if(!(target instanceof View v)||!v.getClass().getName().equals(ROOT))return;
   stateControllers.put(v,new java.lang.ref.WeakReference<>(stateController.get(p.thisObject)));
   float qs=((Number)p.args[0]).floatValue();qsFractions.put(v,Float.isFinite(qs)?Math.max(0f,Math.min(1f,qs)):0f);
   float fraction=((Number)p.args[1]).floatValue();panelFractions.put(v,Float.isFinite(fraction)?Math.max(0f,Math.min(1f,fraction)):0f);roots.add(v);v.invalidate();
  }}));
  // Nubia can dismiss by fading children while the container/panel fraction remains visible.
  // Latch dismissal at its start; stale expansion frames must not resurrect the background.
  XC_MethodHook appearance=new XC_MethodHook(){@Override protected void beforeHookedMethod(MethodHookParam p)throws Throwable{
   if(Looper.myLooper()!=Looper.getMainLooper())return;
   Object target=container.get(p.thisObject);if(!(target instanceof View v)||!v.getClass().getName().equals(ROOT))return;
   if(Boolean.TRUE.equals(p.args[0]))dismissing.remove(v);else {dismissing.add(v);expandedQs.remove(v);}
   roots.add(v);v.invalidate();
  }};
  hooks.add(XposedBridge.hookMethod(fragment.getDeclaredMethod("animateAppearDisapper",boolean.class),appearance));
  hooks.add(XposedBridge.hookMethod(fragment.getDeclaredMethod("animateHeaderShow",boolean.class,Runnable.class),appearance));
  hooks.add(XposedBridge.hookMethod(fragment.getDeclaredMethod("animateHeaderSlidingOut"),new XC_MethodHook(){@Override protected void beforeHookedMethod(MethodHookParam p)throws Throwable{
   if(Looper.myLooper()!=Looper.getMainLooper())return;
   Object target=container.get(p.thisObject);if(target instanceof View v&&v.getClass().getName().equals(ROOT)){dismissing.add(v);expandedQs.remove(v);roots.add(v);v.invalidate();}
  }}));
  Class<?> base=XposedHelpers.findClass("com.zte.qs.tileimpl.QSTileViewBase",loader),wide=XposedHelpers.findClass("com.zte.qs.tileimpl.QSTileViewWide",loader);
  for(Class<?> c:new Class<?>[]{base,wide})for(String name:new String[]{"getBackgroundColorForState","getBackgroundStartColorForState","getBackgroundEndColorForState","getLabelColorForState","getSecondaryLabelColorForState"}){
   for(Method m:c.getDeclaredMethods())if(m.getName().equals(name)&&m.getReturnType()==int.class&&m.getParameterTypes().length>0&&m.getParameterTypes()[0]==int.class)hooks.add(XposedBridge.hookMethod(m,new XC_MethodHook(){@Override protected void afterHookedMethod(MethodHookParam p){if(Looper.myLooper()==Looper.getMainLooper()&&p.thisObject instanceof View v){tiles.add(v);if(!p.hasThrowable())tileStates.put(v,(Integer)p.args[0]);}if(!allowed()||p.hasThrowable())return;int state=(Integer)p.args[0];if(state==0)return;int value=color(name,state);recordColor(name,state,p.getResult(),value);if(value!=0)p.setResult(value);}}));
  }
  Class<?> multi=XposedHelpers.findClass("com.zte.feature.qs.theme.MultiThemeFeature",loader);
  hooks.add(XposedBridge.hookMethod(multi.getDeclaredMethod("getQSIconViewColor",int.class,Context.class,int.class,boolean.class,String.class),new XC_MethodHook(){@Override protected void afterHookedMethod(MethodHookParam p){if(!allowed()||p.hasThrowable())return;int state=(Integer)p.args[2];if(state==0)return;int value=state==2?theme.activeIcon():theme.inactiveIcon();recordColor("icon",state,p.getResult(),value);if(value!=0)p.setResult(value);}}));
  // Invoked by the vendor's dispatchDraw after it applies native clipping, before child tiles draw.
  hooks.add(XposedHelpers.findAndHookMethod(ViewGroup.class,"dispatchDraw",Canvas.class,new XC_MethodHook(){@Override protected void beforeHookedMethod(MethodHookParam p){if(Looper.myLooper()!=Looper.getMainLooper()||!p.thisObject.getClass().getName().equals(ROOT))return;ViewGroup v=(ViewGroup)p.thisObject;roots.add(v);QsHeaderAppearance.observe(v);if(!allowed()||theme.header()==0||dismissing.contains(v)||!v.isAttachedToWindow())return;try{if(!Boolean.TRUE.equals(XposedHelpers.callMethod(v,"getShowQsPanel")))return;var reference=stateControllers.get(v);Object controller=reference==null?null:reference.get();if(controller==null||!Boolean.FALSE.equals(XposedHelpers.callMethod(controller,"isDozing")))return;int state=(Integer)XposedHelpers.callMethod(controller,"getState");if(state<0||state>2)return;float fraction=panelFractions.getOrDefault(v,0f);if(state!=0){if(!expandedQs.contains(v))return;fraction=Math.min(fraction,qsFractions.getOrDefault(v,0f));}if(fraction<=0f)return;draw((Canvas)p.args[0],v,fraction);}catch(Throwable error){failed=true;message="QS background draw stopped: "+error.getClass().getSimpleName();}}}));
  QsHeaderAppearance.install();QsContentTintBackend.install();QsShadeBackend.install(loader);ready=true;message="Ready";
 }catch(Throwable error){for(var h:new ArrayList<>(hooks))try{h.unhook();hooks.remove(h);}catch(Throwable ignored){}failed=true;message="QS appearance unavailable: "+error.getClass().getSimpleName()+" "+error.getMessage();}}
 static boolean unlockedShade(){
  for(var e:new ArrayList<>(stateControllers.entrySet()))try{
   View v=e.getKey();Object controller=e.getValue()==null?null:e.getValue().get();
   if(v!=null&&v.isAttachedToWindow()&&controller!=null&&Boolean.FALSE.equals(XposedHelpers.callMethod(controller,"isDozing"))&&((Integer)XposedHelpers.callMethod(controller,"getState"))==0)return true;
  }catch(Throwable ignored){}return false;
 }
 static boolean tintAllowed(){return allowed();}
 static int contentColor(int state,int part){if(!allowed()||(state!=1&&state!=2))return 0;return switch(part){case 0->state==2?theme.activeIcon():theme.inactiveIcon();case 1->theme.primaryLabel();case 2->theme.secondaryLabel();default->0;};}
 private static boolean allowed(){return active&&ready&&!failed&&Looper.myLooper()==Looper.getMainLooper()&&ClockColorBackend.authorized();}
 private static int color(String name,int state){boolean on=state==2;return switch(name){case "getLabelColorForState"->theme.primaryLabel();case "getSecondaryLabelColorForState"->theme.secondaryLabel();case "getBackgroundEndColorForState"->on&&theme.twoTone()!=0?theme.secondAccent():on?theme.activeBackground():theme.inactiveBackground();default->on&&theme.twoTone()!=0?theme.accent():on?theme.activeBackground():theme.inactiveBackground();};}
 static void prepare(Context c,QsTheme next)throws Exception {
  if(next.header()==0||next.image().isEmpty())return;
  if(next.image().equals(imageHash)&&image!=null)return;long ticket=imageGeneration;
  byte[] bytes;try(InputStream in=c.getContentResolver().openInputStream(Uri.parse("content://"+GuardBrokerPolicy.AUTHORITY+"/qs-image/"+next.image()))){if(in==null)throw new java.io.IOException("QS image unavailable");bytes=in.readNBytes(QsImageStore.MAX_BYTES+1);}
  if(bytes.length>QsImageStore.MAX_BYTES||!next.image().equals(QsImageStore.digest(bytes)))throw new java.io.IOException("QS image validation failed");
  BitmapFactory.Options bounds=new BitmapFactory.Options();bounds.inJustDecodeBounds=true;BitmapFactory.decodeByteArray(bytes,0,bytes.length,bounds);
  if(bounds.outWidth<1||bounds.outHeight<1||bounds.outWidth>1024||bounds.outHeight>1024)throw new java.io.IOException("QS image dimensions rejected");
  Bitmap decoded=BitmapFactory.decodeByteArray(bytes,0,bytes.length);if(decoded==null)throw new java.io.IOException("QS image decode failed");
  if(ticket!=imageGeneration){decoded.recycle();return;}image=decoded;imageHash=next.image();
 }
 private static void draw(Canvas canvas,View root,float fraction){float w=root.getWidth(),h=root.getHeight()*theme.height()/100f;if(w<=0||h<=0)return;int save=canvas.save();try{canvas.clipRect(0,0,w,h);Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);p.setColor(theme.headerColor());p.setAlpha(Math.round(theme.opacity()*255/100f*fraction));Bitmap b=image;if(!theme.image().isEmpty()&&theme.image().equals(imageHash)&&b!=null){float scale=Math.max(w/b.getWidth(),h/b.getHeight());float bw=b.getWidth()*scale,bh=b.getHeight()*scale;canvas.drawBitmap(b,null,new RectF((w-bw)/2,(h-bh)/2,(w+bw)/2,(h+bh)/2),p);}else canvas.drawRect(0,0,w,h,p);p.setColor(Color.BLACK);p.setAlpha(Math.round(theme.dim()*theme.opacity()*255/10000f*fraction));canvas.drawRect(0,0,w,h,p);draws++;}finally{canvas.restoreToCount(save);}}
 static void begin(QsTheme value){if(!end())throw new IllegalStateException("QS color restoration pending");if(!value.any())return;if(!ready||failed)throw new IllegalStateException(message);theme=value;QsShadeBackend.begin(value.shadeBlur(),value.shadeOpacity());QsContentTintBackend.resetSamples();colorCalls.clear();colorOverrides.clear();colorResults.clear();QsHeaderAppearance.begin(value);active=true;long ticket=++generation;new Handler(Looper.getMainLooper()).post(()->{if(active&&ticket==generation&&ClockColorBackend.authorized())refreshColors();});invalidate();}
 private static void invalidate(){QsContentTintBackend.invalidate();for(View v:new ArrayList<>(roots))if(v!=null)v.invalidate();}
 static void observe(View view){String n=view.getClass().getName();if(n.equals("com.zte.qs.tileimpl.QSTileViewWide")||n.equals("com.zte.qs.tileimpl.QSTileViewCircle"))tiles.add(view);}
 private static boolean refreshColors(){boolean ok=true;for(View tile:new ArrayList<>(tiles))if(tile!=null&&tile.isAttachedToWindow())try{XposedHelpers.callMethod(tile,"updateColors");QsContentTintBackend.invalidateTile(tile);tile.invalidate();}catch(Throwable error){ok=false;message="Tile color refresh failed: "+error.getClass().getSimpleName();}return ok;}
 static boolean end(){boolean shadeOk=QsShadeBackend.end();generation++;restorePending|=active;active=false;theme=QsTheme.STOCK;QsHeaderAppearance.end();boolean ok=!restorePending||refreshColors();if(ok)restorePending=false;invalidate();return ok&&shadeOk;}
 static int tileState(View owner){return tileStates.getOrDefault(owner,0);}
 static int[] neonParams(View owner){
  if(!allowed())return null;int state=tileStates.getOrDefault(owner,0);if(state!=1&&state!=2)return null;
  int mode=state==2?theme.activeNeon():theme.inactiveNeon();if(mode==0)return null;
  int first=state==2&&theme.twoTone()!=0?theme.accent():state==2?theme.activeBackground():theme.inactiveBackground();
  if(first==0)first=theme.accent();int second=mode==2?theme.secondAccent():first;
  return new int[]{first,second,theme.neonIntensity(),theme.neonOpacity()};
 }
 static boolean twoTone(){return allowed()&&theme.twoTone()!=0;}
 static boolean healthy(){return !active||!failed;}
 static String status(){
  StringBuilder out=new StringBuilder("QS colors/background: ").append(message).append("; ").append(active?"enabled":"stock").append("; image=").append(imageHash.isEmpty()?"none":"cached").append("; background draws=").append(draws).append("; observed tiles=").append(tiles.size()).append(". ");
  out.append("Applied QS selection (0=Native): active icon=").append(hex(theme.activeIcon())).append(", inactive icon=").append(hex(theme.inactiveIcon())).append(", primary label=").append(hex(theme.primaryLabel())).append(", secondary label=").append(hex(theme.secondaryLabel())).append(", neon active/inactive=").append(theme.activeNeon()).append('/').append(theme.inactiveNeon()).append(", intensity=").append(theme.neonIntensity()).append(", fill opacity=").append(theme.neonOpacity()).append("%. ");
  out.append("QS color callbacks (state 1=inactive, 2=active): ");
  if(colorCalls.isEmpty())out.append("none observed since Apply; open QS and check again. ");
  else for(String key:colorCalls.keySet())out.append(key).append(" calls=").append(colorCalls.get(key)).append(" overrides=").append(colorOverrides.getOrDefault(key,0)).append(' ').append(colorResults.getOrDefault(key,"result unavailable")).append("; ");
  out.append("Callback values do not prove final on-screen pixels; later native tint or alpha may change appearance. ").append(QsHeaderAppearance.status()).append(" ").append(QsContentTintBackend.status()).append(" ").append(QsShadeBackend.status());return out.toString();
 }
 private static String hex(int color){return color==0?"Native":String.format(java.util.Locale.ROOT,"#%08X",color);}
}
