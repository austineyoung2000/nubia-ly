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
        assertNull(SurfaceStyle.Palette.decode(palette.with(17,101).encode()));
    }
    @Test public void notificationScopeDoesNotAlterOtherAreas() {
        var original=SurfaceStyle.Palette.STOCK.with(0,0xff123456).with(5,0xffabcdef);
        var draft=original.with(13,4).with(14,98).with(16,100);
        var merged=SurfaceStyle.Palette.merge(original,draft,"notifications","appearance");
        assertEquals(draft,merged);
        assertEquals(original,SurfaceStyle.Palette.merge(original,draft,"status_bar","colors"));
        assertEquals(original,SurfaceStyle.Palette.merge(original,draft,"quick_settings","brightness"));
        var mixed=draft.with(9,0xff00ff00).with(12,0xffaabbcc);
        var scoped=SurfaceStyle.Palette.merge(original,mixed,"notifications","styles");
        assertEquals(original.notificationFirst(),scoped.notificationFirst());
        assertEquals(original.notificationText(),scoped.notificationText());
        assertEquals(mixed.notificationEffectOpacity(),scoped.notificationEffectOpacity());
        assertEquals(mixed.notificationGlowIntensity(),scoped.notificationGlowIntensity());
    }
    @Test public void styleRangeIncludesGlassButRejectsUnsupported() {
        String base="0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,";
        for(int style=0;style<=8;style++) assertNotNull(SurfaceStyle.decode(base+style));
        assertNull(SurfaceStyle.decode(base+9));
    }
}
