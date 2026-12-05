package com.elitedarkkaiser.nubialy;

import org.junit.Test;
import static org.junit.Assert.*;

public class NotificationPaletteTest {
    @Test public void effectsRoundTripAndLegacyDefaults() {
        var palette = SurfaceStyle.Palette.STOCK.with(9, 0xffaa33ee).with(10, 0xff1144ff)
                .with(13, 7).with(14, 88).with(15, 35).with(16, 70).with(17, 46).with(18, 25);
        assertTrue(palette.valid());
        assertEquals(palette, SurfaceStyle.Palette.decode(palette.encode()));
        var legacy=SurfaceStyle.Palette.decode("0:0:0:0:0:0:0:0:0");
        assertEquals(SurfaceStyle.Palette.STOCK,legacy);
        assertEquals(30,legacy.notificationEffectOpacity());
        assertEquals(60,legacy.notificationGlowIntensity());
        assertEquals(0,legacy.notificationTextShadow());
        var old19=SurfaceStyle.Palette.decode("0:0:0:0:0:0:0:0:0:0:0:0:0:30:60:20:55:35:30");
        assertNotNull(old19);assertEquals(0,old19.notificationTextShadow());assertEquals(0,old19.notificationGlassBlur());
        var shadow=palette.with(19,85);assertEquals(85,shadow.notificationTextShadow());
        assertEquals(shadow,SurfaceStyle.Palette.decode(shadow.encode()));
        // A 20-field palette from the previous release preserves its values and enables no blur.
        var old20=SurfaceStyle.Palette.decode("0:0:0:0:0:0:0:0:0:0:0:0:0:30:60:20:55:35:30:85");
        assertNotNull(old20);assertEquals(85,old20.notificationTextShadow());assertEquals(0,old20.notificationGlassBlur());
        var blur=shadow.with(20,75);assertEquals(75,blur.notificationGlassBlur());
        assertEquals(blur,SurfaceStyle.Palette.decode(blur.encode()));
        assertNull(SurfaceStyle.Palette.decode(blur.with(20,101).encode()));
        assertNull(SurfaceStyle.Palette.decode(blur.with(20,-1).encode()));
        assertNull(SurfaceStyle.Palette.decode(palette.with(19,101).encode()));
        assertNull(SurfaceStyle.Palette.decode(palette.with(17,101).encode()));
    }
    @Test public void notificationScopeDoesNotAlterOtherAreas() {
        var original=SurfaceStyle.Palette.STOCK.with(0,0xff123456).with(5,0xffabcdef);
        var draft=original.with(13,4).with(14,98).with(16,100);
        var merged=SurfaceStyle.Palette.merge(original,draft,"notifications","appearance");
        assertEquals(draft,merged);
        assertEquals(original,SurfaceStyle.Palette.merge(original,draft,"status_bar","colors"));
        assertEquals(original,SurfaceStyle.Palette.merge(original,draft,"quick_settings","brightness"));
        var mixed=draft.with(9,0xff00ff00).with(12,0xffaabbcc).with(19,65).with(20,75);
        var scoped=SurfaceStyle.Palette.merge(original,mixed,"notifications","styles");
        assertEquals(original.notificationFirst(),scoped.notificationFirst());
        assertEquals(original.notificationText(),scoped.notificationText());
        assertEquals(0,scoped.notificationTextShadow());
        assertEquals(65,SurfaceStyle.Palette.merge(original,mixed,"notifications","appearance").notificationTextShadow());
        assertEquals(75,scoped.notificationGlassBlur());
        assertEquals(75,SurfaceStyle.Palette.merge(original,mixed,"notifications","appearance").notificationGlassBlur());
        assertEquals(0,SurfaceStyle.Palette.merge(original,mixed,"quick_settings","background").notificationGlassBlur());
        assertEquals(mixed.notificationEffectOpacity(),scoped.notificationEffectOpacity());
        assertEquals(mixed.notificationGlowIntensity(),scoped.notificationGlowIntensity());
    }
    @Test public void styleRangeIncludesGlassButRejectsUnsupported() {
        String base="0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,";
        for(int style=0;style<=8;style++) assertNotNull(SurfaceStyle.decode(base+style));
        assertNull(SurfaceStyle.decode(base+9));
    }
}
