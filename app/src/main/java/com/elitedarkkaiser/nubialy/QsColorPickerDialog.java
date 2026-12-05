package com.elitedarkkaiser.nubialy;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.text.*;
import android.view.*;
import android.widget.*;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.*;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.slider.Slider;
import com.google.android.material.tabs.TabLayout;
import com.google.android.material.textfield.*;
import java.util.function.IntConsumer;

/** QS color editor inspired by Rising's preset and custom picker. Colors are opaque. */
final class QsColorPickerDialog {
 private QsColorPickerDialog(){}
 private static final int[] PRESETS={0xffffffff,0xff000000,0xff6750a4,0xffe91e63,0xff2196f3,0xff4caf50,0xffff9800,0xff00bcd4,0xffff5722,0xff9c27b0,0xff3f51b5,0xff009688,0xfff44336,0xffffeb3b,0xff8bc34a,0xff607d8b};
 static AlertDialog show(AppCompatActivity a,String title,int initial,IntConsumer use){
  if(!ClockColorPolicy.valid(initial))throw new IllegalArgumentException("Opaque color required");
  int[] draft={initial};boolean[] updating={false};
  LinearLayout root=new LinearLayout(a);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(dp(a,24),dp(a,8),dp(a,24),dp(a,8));
  View preview=new View(a);preview.setTag("qs-picker-preview");preview.setContentDescription("Selected color");root.addView(preview,new LinearLayout.LayoutParams(-1,dp(a,48)));
  TabLayout tabs=new TabLayout(a);tabs.setTag("qs-picker-tabs");tabs.addTab(tabs.newTab().setText("Preset"));tabs.addTab(tabs.newTab().setText("Custom"));root.addView(tabs);
  LinearLayout presets=new LinearLayout(a);presets.setOrientation(LinearLayout.VERTICAL);presets.setTag("qs-picker-presets");root.addView(presets);
  LinearLayout custom=new LinearLayout(a);custom.setOrientation(LinearLayout.VERTICAL);custom.setTag("qs-picker-custom");root.addView(custom);custom.setVisibility(View.GONE);
  HsvPicker spectrum=new HsvPicker(a);spectrum.setTag("qs-picker-spectrum");spectrum.setContentDescription("Color spectrum, drag to select hue and saturation");custom.addView(spectrum,new LinearLayout.LayoutParams(-1,dp(a,160)));
  TextView brightnessLabel=new TextView(a);brightnessLabel.setText("Brightness");custom.addView(brightnessLabel);
  Slider brightness=new Slider(a);brightness.setTag("qs-picker-brightness");brightness.setContentDescription("Brightness");brightness.setValueFrom(0);brightness.setValueTo(100);brightness.setStepSize(1);custom.addView(brightness);
  TextInputLayout field=new TextInputLayout(a);field.setTag("color-picker-field");field.setHint("Hex color · RRGGBB");custom.addView(field);TextInputEditText hex=new TextInputEditText(a);hex.setTag("color-picker-hex");hex.setSingleLine(true);hex.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);field.addView(hex);
  View[] swatches=new View[PRESETS.length];
  Runnable update=()->{updating[0]=true;GradientDrawable bg=new GradientDrawable();bg.setColor(draft[0]);bg.setCornerRadius(dp(a,12));bg.setStroke(dp(a,1),a.getColor(R.color.on_surface_variant));preview.setBackground(bg);hex.setText(ClockColorPolicy.hex(draft[0]));float[] hsv=new float[3];Color.colorToHSV(draft[0],hsv);brightness.setValue(Math.round(hsv[2]*100));spectrum.setColor(draft[0]);field.setError(null);for(int i=0;i<swatches.length;i++){View sw=swatches[i];if(sw!=null){GradientDrawable circle=new GradientDrawable();circle.setShape(GradientDrawable.OVAL);circle.setColor(PRESETS[i]);circle.setStroke(dp(a,PRESETS[i]==draft[0]?3:1),a.getColor(PRESETS[i]==draft[0]?R.color.primary:R.color.on_surface_variant));sw.setBackground(circle);sw.setSelected(PRESETS[i]==draft[0]);}}updating[0]=false;};
  for(int row=0;row<4;row++){LinearLayout line=new LinearLayout(a);line.setGravity(Gravity.CENTER);presets.addView(line);for(int col=0;col<4;col++){int index=row*4+col;View sw=new View(a);sw.setTag("qs-picker-preset:"+index);sw.setContentDescription("Color "+ClockColorPolicy.hex(PRESETS[index]));sw.setClickable(true);sw.setFocusable(true);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(a,48),dp(a,48));lp.setMargins(dp(a,5),dp(a,5),dp(a,5),dp(a,5));line.addView(sw,lp);swatches[index]=sw;sw.setOnClickListener(v->{draft[0]=PRESETS[index];update.run();});}}
  tabs.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener(){public void onTabSelected(TabLayout.Tab t){presets.setVisibility(t.getPosition()==0?View.VISIBLE:View.GONE);custom.setVisibility(t.getPosition()==1?View.VISIBLE:View.GONE);}public void onTabUnselected(TabLayout.Tab t){}public void onTabReselected(TabLayout.Tab t){}});
  spectrum.onColor=color->{draft[0]=color;update.run();};
  brightness.addOnChangeListener((s,v,user)->{if(!user||updating[0])return;float[] hsv=new float[3];Color.colorToHSV(draft[0],hsv);hsv[2]=v/100f;draft[0]=Color.HSVToColor(hsv);update.run();});
  hex.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int count,int after){}public void afterTextChanged(Editable e){}public void onTextChanged(CharSequence s,int st,int before,int count){if(updating[0])return;Integer value=ClockColorPolicy.parse(s.toString());field.setError(value==null?"Enter six hex digits.":null);if(value!=null){draft[0]=value;updating[0]=true;GradientDrawable bg=new GradientDrawable();bg.setColor(value);bg.setCornerRadius(dp(a,12));preview.setBackground(bg);float[] hsv=new float[3];Color.colorToHSV(value,hsv);brightness.setValue(Math.round(hsv[2]*100));spectrum.setColor(value);updating[0]=false;}}});
  update.run();ScrollView scroll=new ScrollView(a);scroll.setFillViewport(false);scroll.addView(root);
  AlertDialog dialog=new MaterialAlertDialogBuilder(a).setTitle(title).setView(scroll).setNegativeButton("Cancel",null).setPositiveButton("Use color",null).create();
  DefaultLifecycleObserver life=new DefaultLifecycleObserver(){@Override public void onDestroy(LifecycleOwner owner){dialog.dismiss();}};a.getLifecycle().addObserver(life);dialog.setOnDismissListener(v->a.getLifecycle().removeObserver(life));dialog.show();
  dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{if(ClockColorPolicy.parse(hex.getText()==null?null:hex.getText().toString())==null){tabs.getTabAt(1).select();field.setError("Enter six hex digits.");return;}use.accept(draft[0]);dialog.dismiss();});return dialog;
 }
 private static int dp(Context a,float n){return Math.round(n*a.getResources().getDisplayMetrics().density);}
 private static final class HsvPicker extends View {
  final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);float hue,saturation,value;IntConsumer onColor=c->{};
  HsvPicker(Context c){super(c);setFocusable(true);}
  void setColor(int color){float[] hsv=new float[3];Color.colorToHSV(color,hsv);hue=hsv[0];saturation=hsv[1];value=hsv[2];invalidate();}
  @Override protected void onDraw(Canvas c){super.onDraw(c);float w=getWidth(),h=getHeight();if(w<=0||h<=0)return;int[] colors={Color.RED,Color.YELLOW,Color.GREEN,Color.CYAN,Color.BLUE,Color.MAGENTA,Color.RED};paint.setShader(new LinearGradient(0,0,w,0,colors,null,Shader.TileMode.CLAMP));c.drawRect(0,0,w,h,paint);paint.setShader(new LinearGradient(0,0,0,h,Color.TRANSPARENT,Color.WHITE,Shader.TileMode.CLAMP));c.drawRect(0,0,w,h,paint);paint.setShader(null);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(dp(getContext(),2));paint.setColor(Color.BLACK);c.drawCircle(hue/360f*w,(1-saturation)*h,dp(getContext(),7),paint);paint.setStrokeWidth(dp(getContext(),1));paint.setColor(Color.WHITE);c.drawCircle(hue/360f*w,(1-saturation)*h,dp(getContext(),6),paint);paint.setStyle(Paint.Style.FILL);}
  @Override public boolean onTouchEvent(android.view.MotionEvent e){if(e.getAction()==android.view.MotionEvent.ACTION_DOWN||e.getAction()==android.view.MotionEvent.ACTION_MOVE){hue=Math.max(0,Math.min(360,e.getX()/Math.max(1,getWidth())*360));saturation=1-Math.max(0,Math.min(1,e.getY()/Math.max(1,getHeight())));if(value==0f)value=1f;onColor.accept(Color.HSVToColor(new float[]{hue,saturation,value}));if(e.getAction()==android.view.MotionEvent.ACTION_DOWN)performClick();return true;}return e.getAction()==android.view.MotionEvent.ACTION_UP||super.onTouchEvent(e);}
  @Override public boolean performClick(){super.performClick();return true;}
 }
}
