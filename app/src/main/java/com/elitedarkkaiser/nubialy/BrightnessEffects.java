package com.elitedarkkaiser.nubialy;

import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import java.util.function.BooleanSupplier;

/** Draw-only slider treatments. The native progress drawable retains its clipping and level. */
public final class BrightnessEffects {
    public static final String[] NAMES={"Stock","Outline","Neumorph","Thin","Neon","Dual Neon","Glass"};
    private BrightnessEffects(){}
    public static boolean draw(int style,Canvas canvas,GradientDrawable drawable,float density,boolean fill,SurfaceStyle.Palette palette,BooleanSupplier allowed,QsOutlineRenderer.NativeDraw nativeDraw)throws Throwable{
        if(style==4||style==5){
            int first=fill?palette.first():(palette.brightnessTrack()==0?palette.first():palette.brightnessTrack());
            int second=style==5?palette.second():first;
            return QsNeonRenderer.draw(canvas,drawable,density,first,second,65,fill?80:35,allowed,nativeDraw);
        }
        if(style==6){
            // Distinct opacity keeps the filled portion legible while both layers retain glass highlights.
            return QsGlassRenderer.draw(canvas,drawable,density,fill?65:24,25,55,35,25,allowed);
        }
        if(style==1){
            if(!allowed.getAsBoolean()||drawable.getBounds().isEmpty())return false;
            int saved=canvas.saveLayer(new RectF(drawable.getBounds()),null);boolean complete=false;
            try{if(!QsOutlineRenderer.draw(canvas,drawable,density,allowed,nativeDraw)||!allowed.getAsBoolean())return false;complete=true;return true;}
            finally{try{if(!complete)canvas.drawColor(Color.TRANSPARENT,PorterDuff.Mode.CLEAR);}finally{canvas.restoreToCount(saved);}}
        }
        if(style==2)return QsTileEffects.draw(3,canvas,drawable,density,allowed,nativeDraw);
        if(style!=3||!allowed.getAsBoolean()||!Float.isFinite(density)||density<=0||drawable.getShape()!=GradientDrawable.RECTANGLE||drawable.getBounds().isEmpty())return false;
        RectF bounds=new RectF(drawable.getBounds());float height=Math.min(bounds.height(),4*density);
        RectF line=new RectF(bounds.left,bounds.centerY()-height/2,bounds.right,bounds.centerY()+height/2);
        int layer=canvas.saveLayer(bounds,null);boolean complete=false;
        try{
            Path clip=new Path();clip.addRoundRect(line,height/2,height/2,Path.Direction.CW);canvas.clipPath(clip);
            if(!allowed.getAsBoolean())return false;nativeDraw.draw();if(!allowed.getAsBoolean())return false;
            complete=true;return true;
        }finally{try{if(!complete)canvas.drawColor(Color.TRANSPARENT,PorterDuff.Mode.CLEAR);}finally{canvas.restoreToCount(layer);}}
    }
}
