package com.elitedarkkaiser.nubialy;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public final class QsNeonRendererTest {
    @Test public void haloFollowsCircularAndRoundedTileCorners() throws Throwable {
        for (boolean circle : new boolean[]{true, false}) {
            GradientDrawable tile = new GradientDrawable();
            tile.setBounds(40, 40, 140, 140);
            if (circle) tile.setShape(GradientDrawable.OVAL);
            else tile.setCornerRadius(30);
            Bitmap image = Bitmap.createBitmap(180, 180, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(image);
            assertTrue(QsNeonRenderer.draw(canvas, tile, 1f, Color.RED, Color.BLUE, 100, 0,
                    () -> true, () -> QsNeonRenderer.drawFill(canvas, tile, Color.RED, Color.BLUE)));
            assertEquals("halo must not fill the square corner", 0, Color.alpha(image.getPixel(40, 40)));
            assertTrue("halo should follow the tile edge", Color.alpha(image.getPixel(39, 90)) > 0);
            image.recycle();
            QsNeonRenderer.clear();
        }
    }
    @Test public void haloFadesWithinTileRelativeSpaceAndRespectsCanvasClip() throws Throwable {
        GradientDrawable tile = new GradientDrawable();
        tile.setBounds(20, 20, 180, 120);
        tile.setCornerRadius(25);
        Bitmap image = Bitmap.createBitmap(200, 140, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(image);
        canvas.clipRect(16, 0, 200, 140);
        assertTrue(QsNeonRenderer.draw(canvas, tile, 1f, Color.RED, Color.BLUE, 100, 0,
                () -> true, () -> QsNeonRenderer.drawFill(canvas, tile, Color.RED, Color.BLUE)));
        assertEquals(0, Color.alpha(image.getPixel(15, 70)));
        assertTrue("halo should remain visible beside the tile", Color.alpha(image.getPixel(19, 70)) > 0);
        assertTrue("clipped edge should fade instead of ending abruptly",
                Color.alpha(image.getPixel(16, 70)) < Color.alpha(image.getPixel(19, 70)));
        assertEquals(0, Color.alpha(image.getPixel(100, 70)));
        image.recycle();
        QsNeonRenderer.clear();
    }
    @Test public void dualNeonFillBlendsColorsWithoutGlow() throws Throwable {
        GradientDrawable tile = new GradientDrawable();
        tile.setBounds(0, 0, 160, 100);
        tile.setCornerRadius(20);
        Bitmap image = Bitmap.createBitmap(160, 100, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(image);
        assertTrue(QsNeonRenderer.draw(canvas, tile, 1f, Color.RED, Color.BLUE, 0, 100,
                () -> true, () -> QsNeonRenderer.drawFill(canvas, tile, Color.RED, Color.BLUE)));
        assertTrue(Color.red(image.getPixel(20, 50)) > Color.blue(image.getPixel(20, 50)));
        assertTrue(Color.blue(image.getPixel(140, 50)) > Color.red(image.getPixel(140, 50)));
        assertEquals(255, Color.alpha(image.getPixel(80, 50)));
        image.recycle();
        QsNeonRenderer.clear();
    }
    @Test public void translucentFillPreservesNativeStateAndBrightNeonEdge() throws Throwable {
        for (boolean active : new boolean[]{false, true}) {
            GradientDrawable tile = new GradientDrawable();
            tile.setColor(active ? Color.BLUE : Color.RED);
            tile.setBounds(0, 0, 160, 160);
            tile.setCornerRadius(40);
            Bitmap image = Bitmap.createBitmap(160, 160, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(image);
            assertTrue(QsNeonRenderer.draw(canvas, tile, 1f, Color.GREEN, Color.GREEN, 100, 30,
                    () -> true, () -> tile.draw(canvas)));
            int center = image.getPixel(80, 80);
            assertEquals(76, Color.alpha(center), 5);
            assertTrue("Neon edge should remain brighter than the fill",
                    Color.alpha(image.getPixel(2, 80)) > Color.alpha(center));
            assertEquals(255, tile.getAlpha());
            assertEquals(active ? 255 : 0, Color.blue(center), 5);
            image.recycle();
            QsNeonRenderer.clear();
        }
    }
}

