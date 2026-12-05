package com.elitedarkkaiser.nubialy.xposed;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.os.Looper;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedHelpers;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

/** Temporary drawing effects confined to text belonging to an attached notification row. */
final class NotificationTextBackend {
    private static final String ROW="com.android.systemui.statusbar.notification.row.ExpandableNotificationRow";
    private static final String EXTRA="nubialy.notification.text.state";
    private static final Set<View> seen=Collections.newSetFromMap(new WeakHashMap<>());
    private static XC_MethodHook.Unhook hook;
    private static boolean active;
    private record DrawState(Paint paint,float radius,float dx,float dy,int color,int layer) {}
    private static boolean eligible(View v){
        if(!(v instanceof TextView)||v instanceof EditText||!v.isAttachedToWindow())return false;
        for(int depth=0;depth<32&&v.getParent() instanceof View;depth++){
            v=(View)v.getParent();
            if(v.getClass().getName().equals(ROW))return v.isAttachedToWindow();
        }
        return false;
    }
    static void begin(int color){begin(color,0);}
    static void begin(int color,int shadow){
        if(Looper.myLooper()!=Looper.getMainLooper()||color!=0&&(color>>>24)!=255||shadow<0||shadow>100)throw new IllegalArgumentException();
        if(!end())throw new IllegalStateException("Notification text cleanup incomplete");
        if(color==0&&shadow==0)return;
        Paint filter=new Paint();if(color!=0)filter.setColorFilter(new PorterDuffColorFilter(color,PorterDuff.Mode.SRC_IN));
        try{
            hook=XposedHelpers.findAndHookMethod(TextView.class,"onDraw",Canvas.class,new XC_MethodHook(1000){
                @Override protected void beforeHookedMethod(MethodHookParam p){
                    if(!active||Looper.myLooper()!=Looper.getMainLooper()||!ClockColorBackend.authorized()||!(p.thisObject instanceof TextView v)||!eligible(v))return;
                    Paint paint=null;float radius=0,dx=0,dy=0;int oldColor=0,layer=0;boolean captured=false;
                    try{
                        Canvas c=(Canvas)p.args[0];
                        if(shadow>0){
                            paint=v.getPaint();radius=paint.getShadowLayerRadius();dx=paint.getShadowLayerDx();dy=paint.getShadowLayerDy();oldColor=paint.getShadowLayerColor();captured=true;
                            int textColor=color!=0?color:v.getCurrentTextColor();
                            // Contrast with the selected or native base text color, without changing it.
                            int luminance=299*((textColor>>16)&255)+587*((textColor>>8)&255)+114*(textColor&255);
                            int shadowColor=((int)(Math.round(2.2*shadow))<<24)|(luminance>=128000?0x000000:0xffffff);
                            float density=v.getResources().getDisplayMetrics().density;
                            paint.setShadowLayer((1f+2f*shadow/100f)*density,0f,0.5f*density,shadowColor);
                        }
                        if(color!=0)layer=c.saveLayer(0,0,v.getWidth(),v.getHeight(),filter);
                        p.setObjectExtra(EXTRA,new DrawState(paint,radius,dx,dy,oldColor,layer));seen.add(v);
                    }catch(Throwable ignored){
                        if(layer!=0)try{((Canvas)p.args[0]).restoreToCount(layer);}catch(Throwable ignoredAgain){}
                        if(captured)try{paint.setShadowLayer(radius,dx,dy,oldColor);}catch(Throwable ignoredAgain){}
                    }
                }
                @Override protected void afterHookedMethod(MethodHookParam p){
                    Object saved=p.getObjectExtra(EXTRA);if(!(saved instanceof DrawState state))return;
                    try{if(state.layer()!=0)((Canvas)p.args[0]).restoreToCount(state.layer());}catch(Throwable ignored){}
                    try{if(state.paint()!=null)state.paint().setShadowLayer(state.radius(),state.dx(),state.dy(),state.color());}catch(Throwable ignored){}
                }
            });active=true;
        }catch(Throwable failure){end();throw new IllegalStateException("Notification text unavailable",failure);}
    }
    static boolean end(){active=false;if(hook!=null)try{hook.unhook();hook=null;}catch(Throwable ignored){}
        for(View v:new ArrayList<>(seen))try{v.invalidate();}catch(Throwable ignored){}
        seen.clear();return hook==null;
    }
    static boolean healthy(){return active||hook==null;}
}
