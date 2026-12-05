package com.elitedarkkaiser.nubialy;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=35)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public final class NotificationGlassRendererTest {
    private static GradientDrawable card() {
        GradientDrawable d=new GradientDrawable();
        d.setBounds(10,10,190,90);
        d.setCornerRadius(18);
        d.setColor(Color.WHITE);
        return d;
    }
    private static Bitmap draw(int background,int highlight) {
        Bitmap image=Bitmap.createBitmap(200,100,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(image);canvas.drawColor(background);
        int saves=canvas.getSaveCount();GradientDrawable d=card();
        assertTrue(QsGlassRenderer.drawNotification(canvas,d,2,0,0,highlight,0,0,()->true));
        assertEquals(saves,canvas.getSaveCount());
        assertEquals(new Rect(10,10,190,90),d.getBounds());
        return image;
    }
    private static int maxDifference(Bitmap a,Bitmap b,int l,int t,int r,int bottom) {
        int max=0;
        for(int y=t;y<bottom;y++)for(int x=l;x<r;x++){
            int p=a.getPixel(x,y),q=b.getPixel(x,y);
            max=Math.max(max,Math.max(Math.abs(Color.red(p)-Color.red(q)),
                    Math.max(Math.abs(Color.green(p)-Color.green(q)),Math.abs(Color.blue(p)-Color.blue(q)))));
        }
        return max;
    }
    @Test public void clearRimStaysLightWithoutASeparateDarkOutline() {
        for(int background:new int[]{Color.BLACK,Color.GRAY,Color.WHITE}) {
            Bitmap off=draw(background,0),on=draw(background,100);
            assertEquals(background,off.getPixel(100,50));
            assertEquals("center stays clear",background,on.getPixel(100,50));
            assertEquals("rounded corners remain clear",background,on.getPixel(10,10));
            assertEquals("outside stays clear",background,on.getPixel(5,50));
            if(background!=Color.WHITE) {
                assertTrue("top rim on "+background,maxDifference(on,off,40,10,160,15)>2);
                assertTrue("bottom rim on "+background,maxDifference(on,off,40,85,160,90)>2);
                assertTrue("left rim on "+background,maxDifference(on,off,10,30,15,70)>2);
                assertTrue("right rim on "+background,maxDifference(on,off,185,30,190,70)>2);
            }
            // A clear light rim cannot be seen against pure white, but it must not
            // produce a second dark contour on a light or mid-tone background.
            for(int y=10;y<18;y++) {
                int pixel=on.getPixel(100,y);
                assertTrue("no dark top outline on "+background,Color.red(pixel)>=Color.red(background));
            }
            for(int y=82;y<90;y++) {
                int pixel=on.getPixel(100,y);
                assertTrue("no dark bottom outline on "+background,Color.red(pixel)>=Color.red(background));
            }
            off.recycle();on.recycle();
        }
    }
    @Test public void revokedDrawClearsPartialLayerAndRestoresCanvas() {
        Bitmap image=Bitmap.createBitmap(200,100,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(image);canvas.drawColor(Color.BLUE);int saves=canvas.getSaveCount();
        AtomicInteger calls=new AtomicInteger();
        assertFalse(QsGlassRenderer.drawNotification(canvas,card(),2,30,0,100,30,30,()->calls.incrementAndGet()<3));
        assertEquals(saves,canvas.getSaveCount());
        assertEquals(Color.BLUE,image.getPixel(100,50));
        assertEquals(Color.BLUE,image.getPixel(100,11));
        image.recycle();
    }
    @Test public void reflectionAndDepthRemainIndependentAtZeroFill() {
        Bitmap plain=Bitmap.createBitmap(200,100,Bitmap.Config.ARGB_8888);
        Bitmap reflective=Bitmap.createBitmap(200,100,Bitmap.Config.ARGB_8888);
        Bitmap deep=Bitmap.createBitmap(200,100,Bitmap.Config.ARGB_8888);
        for(Bitmap image:new Bitmap[]{plain,reflective,deep})new Canvas(image).drawColor(Color.GRAY);
        assertTrue(QsGlassRenderer.drawNotification(new Canvas(plain),card(),2,0,0,0,0,0,()->true));
        assertTrue(QsGlassRenderer.drawNotification(new Canvas(reflective),card(),2,0,0,0,100,0,()->true));
        assertTrue(QsGlassRenderer.drawNotification(new Canvas(deep),card(),2,0,0,0,0,100,()->true));
        assertEquals(Color.GRAY,plain.getPixel(100,20));
        assertEquals(Color.GRAY,plain.getPixel(100,80));
        assertTrue("reflection lightens the upper surface even with no fill",
                Color.red(reflective.getPixel(100,20))>Color.red(plain.getPixel(100,20)));
        assertTrue("depth darkens the lower surface even with no fill",
                Color.red(deep.getPixel(100,80))<Color.red(plain.getPixel(100,80)));
        assertEquals("reflection stays within card",Color.GRAY,reflective.getPixel(5,20));
        assertEquals("depth stays within card",Color.GRAY,deep.getPixel(5,80));
        plain.recycle();reflective.recycle();deep.recycle();
    }
    @Test public void originalQsGlassStillPreservesFillCornersAndCanvas() {
        Bitmap off=Bitmap.createBitmap(200,100,Bitmap.Config.ARGB_8888);
        assertTrue(QsGlassRenderer.draw(new Canvas(off),card(),2,25,0,0,0,0,()->true));
        Bitmap image=Bitmap.createBitmap(200,100,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(image);int saves=canvas.getSaveCount();
        assertTrue(QsGlassRenderer.draw(canvas,card(),2,25,0,100,0,0,()->true));
        assertEquals(saves,canvas.getSaveCount());
        assertTrue("QS fill remains visible",Color.alpha(image.getPixel(100,50))>0);
        assertEquals(Color.TRANSPARENT,image.getPixel(10,10));
        assertEquals(Color.TRANSPARENT,image.getPixel(5,50));
        boolean brighterRim=false;
        for(int y=10;y<15;y++)for(int x=40;x<160;x++)
            brighterRim|=Color.alpha(image.getPixel(x,y))>Color.alpha(off.getPixel(x,y));
        assertTrue("QS edge responds to its highlight setting",brighterRim);
        off.recycle();image.recycle();
    }
    @Test public void notificationPreviewUsesGlassControlsInsteadOfOpaquePlaceholder() {
        SurfaceStyle.Palette clear=SurfaceStyle.Palette.STOCK.with(13,0).with(16,0).with(17,0).with(18,0);
        Bitmap off=Bitmap.createBitmap(200,100,Bitmap.Config.ARGB_8888);
        Bitmap on=Bitmap.createBitmap(200,100,Bitmap.Config.ARGB_8888);
        NotificationStylePreview.paint(new Canvas(off),8,200,100,1,0,clear);
        NotificationStylePreview.paint(new Canvas(on),8,200,100,1,0,clear.with(16,100));
        assertEquals("zero fill leaves preview clear",Color.TRANSPARENT,on.getPixel(100,38));
        int onEdge=0,offEdge=0;
        for(int y=4;y<8;y++)for(int x=40;x<160;x++) {
            onEdge=Math.max(onEdge,Color.alpha(on.getPixel(x,y)));
            offEdge=Math.max(offEdge,Color.alpha(off.getPixel(x,y)));
        }
        assertTrue("preview edge follows highlight slider",onEdge>offEdge);
        off.recycle();on.recycle();
    }
}
