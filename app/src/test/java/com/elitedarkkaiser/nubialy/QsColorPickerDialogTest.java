package com.elitedarkkaiser.nubialy;
import android.view.View;
import androidx.appcompat.app.AppCompatActivity;
import com.google.android.material.tabs.TabLayout;
import com.google.android.material.textfield.TextInputEditText;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
@RunWith(RobolectricTestRunner.class) @Config(sdk=35)
public class QsColorPickerDialogTest {
 @Test public void presetAndHexRemainDraftUntilConfirmed(){
  var c=Robolectric.buildActivity(AppCompatActivity.class);var a=c.get();a.setTheme(R.style.Theme_NubiaLy);c.setup();int[] selected={0};
  var d=QsColorPickerDialog.show(a,"Tile color",0xff123456,color->selected[0]=color);var root=d.getWindow().getDecorView();
  ((View)root.findViewWithTag("qs-picker-preset:3")).performClick();assertEquals(0,selected[0]);
  ((TabLayout)root.findViewWithTag("qs-picker-tabs")).getTabAt(1).select();
  TextInputEditText hex=root.findViewWithTag("color-picker-hex");hex.setText("#12ABEF");assertEquals(0,selected[0]);d.getButton(-1).performClick();assertEquals(0xff12abef,selected[0]);assertFalse(d.isShowing());c.pause().stop().destroy();
 }
 @Test public void cancelDoesNotSave(){var c=Robolectric.buildActivity(AppCompatActivity.class);var a=c.get();a.setTheme(R.style.Theme_NubiaLy);c.setup();int[] calls={0};var d=QsColorPickerDialog.show(a,"Color",0xffffffff,color->calls[0]++);d.getWindow().getDecorView().findViewWithTag("qs-picker-preset:1").performClick();d.cancel();assertEquals(0,calls[0]);c.pause().stop().destroy();}
}
