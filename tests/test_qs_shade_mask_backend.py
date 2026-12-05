"""Exercise the scoped mask draw hook without mutating the native background."""
from pathlib import Path
import subprocess,tempfile
root=Path(__file__).resolve().parents[1]
s={
'android/os/Looper.java':'''package android.os;public class Looper {static final Looper L=new Looper();public static Looper myLooper(){return L;}public static Looper getMainLooper(){return L;}}''',
'android/graphics/Rect.java':'''package android.graphics;public class Rect {public boolean isEmpty(){return false;}}''',
'android/graphics/RectF.java':'''package android.graphics;public class RectF {public RectF(Rect r){}}''',
'android/graphics/Canvas.java':'''package android.graphics;public class Canvas {public int alpha=-1,saves,restores;public boolean getClipBounds(Rect r){return true;}public int saveLayerAlpha(RectF r,int a){alpha=a;saves++;return saves;}public void restoreToCount(int i){restores++;}}''',
'android/graphics/drawable/Drawable.java':'''package android.graphics.drawable;public class Drawable {}''',
'android/graphics/drawable/BitmapDrawable.java':'''package android.graphics.drawable;public class BitmapDrawable extends Drawable {}''',
'android/graphics/drawable/LayerDrawable.java':'''package android.graphics.drawable;public class LayerDrawable extends Drawable {}''',
'android/view/View.java':'''package android.view;import android.graphics.drawable.Drawable;public class View {public boolean attached=true;public View root=this;public Drawable bg;public int invalidations;public boolean isAttachedToWindow(){return attached;}public View getRootView(){return root;}public Drawable getBackground(){return bg;}public void invalidate(){invalidations++;}public void drawBackground(android.graphics.Canvas c){}}''',
'com/android/systemui/shade/NotificationShadeWindowView.java':'''package com.android.systemui.shade;public class NotificationShadeWindowView extends android.view.View {}''',
'com/android/systemui/shade/NotificationsQuickSettingsContainer.java':'''package com.android.systemui.shade;public class NotificationsQuickSettingsContainer extends android.view.View {}''',
'de/robv/android/xposed/XC_MethodHook.java':'''package de.robv.android.xposed;import java.util.*;public class XC_MethodHook {public static class MethodHookParam {public Object thisObject;public Object[] args;Map<String,Object> data=new HashMap<>();public void setObjectExtra(String k,Object v){data.put(k,v);}public Object getObjectExtra(String k){return data.get(k);}}protected void beforeHookedMethod(MethodHookParam p){}protected void afterHookedMethod(MethodHookParam p){}public void before(MethodHookParam p){beforeHookedMethod(p);}public void after(MethodHookParam p){afterHookedMethod(p);}}''',
'de/robv/android/xposed/XposedHelpers.java':'''package de.robv.android.xposed;public class XposedHelpers {public static XC_MethodHook hook;public static void findAndHookMethod(Class<?> c,String n,Object... args){hook=(XC_MethodHook)args[args.length-1];}}''',
'com/elitedarkkaiser/nubialy/xposed/QsShadeBackend.java':'''package com.elitedarkkaiser.nubialy.xposed;public class QsShadeBackend {static int opacity=100;static int maskOpacity(){return opacity;}}''',
'com/elitedarkkaiser/nubialy/xposed/Test.java':'''package com.elitedarkkaiser.nubialy.xposed;import android.graphics.*;import android.graphics.drawable.*;import android.view.*;import de.robv.android.xposed.*;import com.android.systemui.shade.*;public class Test {static void check(boolean b){if(!b)throw new AssertionError();}static void draw(View v,Canvas c){var p=new XC_MethodHook.MethodHookParam();p.thisObject=v;p.args=new Object[]{c};XposedHelpers.hook.before(p);XposedHelpers.hook.after(p);}public static void main(String[] a){QsShadeMaskBackend.install();var v=new NotificationsQuickSettingsContainer();v.root=new NotificationShadeWindowView();v.bg=new BitmapDrawable();var original=v.bg;QsShadeBackend.opacity=25;Canvas c=new Canvas();draw(v,c);check(c.alpha==64&&c.saves==1&&c.restores==1&&v.bg==original);QsShadeMaskBackend.invalidate();check(v.invalidations==1);v.bg=new LayerDrawable();c=new Canvas();draw(v,c);check(c.alpha==64&&c.restores==1);QsShadeBackend.opacity=100;c=new Canvas();draw(v,c);check(c.saves==0);v.bg=new Drawable();QsShadeBackend.opacity=25;c=new Canvas();draw(v,c);check(c.saves==0);v.bg=original;v.root=new View();c=new Canvas();draw(v,c);check(c.saves==0);v.root=new NotificationShadeWindowView();v.attached=false;c=new Canvas();draw(v,c);check(c.saves==0);System.out.println("shade mask: scoped bitmap/layer backgrounds, stock, root and detached checks passed");}}'''
}
with tempfile.TemporaryDirectory() as d:
 p=Path(d)
 for n,c in s.items():
  f=p/n;f.parent.mkdir(parents=True,exist_ok=True);f.write_text(c)
 files=[str(x) for x in p.rglob('*.java')]+[str(root/'app/src/main/java/com/elitedarkkaiser/nubialy/xposed/QsShadeMaskBackend.java')]
 subprocess.run(['java','com.sun.tools.javac.Main','-d',str(p/'classes'),*files],check=True)
 subprocess.run(['java','-cp',str(p/'classes'),'com.elitedarkkaiser.nubialy.xposed.Test'],check=True)
