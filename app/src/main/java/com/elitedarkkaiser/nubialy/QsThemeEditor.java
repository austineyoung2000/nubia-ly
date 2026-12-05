package com.elitedarkkaiser.nubialy;
import android.graphics.*;
import android.view.View;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.slider.Slider;
import com.elitedarkkaiser.nubialy.SurfaceStyle.QsTheme;
import java.util.*;
import java.util.function.*;
/** Focused pages share the established hex/RGB picker and one parent draft/save worker. */
final class QsThemeEditor {
 private final AppCompatActivity a;private final Supplier<QsTheme> read;private final Consumer<QsTheme> save;private final Runnable pick;
 private IntSupplier tileStyle=()->0;
 void tileStyleSupplier(IntSupplier supplier){tileStyle=supplier;}
 private Runnable chooseClockFont=()->{};void clockFontPicker(Runnable picker){chooseClockFont=picker;}
 private Bitmap previewImage;private String previewHash="";
 void image(Bitmap bitmap,String hash){previewImage=bitmap;previewHash=hash;refresh();}
 private final List<View> previews=new ArrayList<>();private final List<Runnable> labels=new ArrayList<>();
 QsThemeEditor(AppCompatActivity a,Supplier<QsTheme> read,Consumer<QsTheme> save,Runnable pick){this.a=a;this.read=read;this.save=save;this.pick=pick;}
 private int dp(float v){return PersonalizationUi.dp(a,v);}
 private TextView text(String value,int size){TextView v=new TextView(a);v.setText(value);v.setTextSize(size);v.setTextColor(a.getColor(R.color.on_surface));v.setPadding(0,dp(10),0,dp(8));return v;}
 private MaterialButton button(LinearLayout p,String label){MaterialButton b=new MaterialButton(a);b.setText(label);b.setCornerRadius(dp(28));p.addView(b,new LinearLayout.LayoutParams(-1,-2));return b;}
 private void change(int key,int value){save.accept(read.get().with(key,value));refresh();}
 void refresh(){for(Runnable r:labels)r.run();for(View v:previews)v.invalidate();}
 private void preview(LinearLayout parent){View view=new View(a){final Paint p=new Paint(3);@Override protected void onDraw(Canvas c){super.onDraw(c);QsTheme t=read.get();float w=getWidth(),h=getHeight();p.setShader(null);p.setColor(t.header()!=0?t.headerColor():0xff303036);c.drawRoundRect(0,0,w,h,dp(24),dp(24),p);if(t.header()!=0&&previewImage!=null&&t.image().equals(previewHash)){int save=c.save();c.clipRect(0,0,w,h);float scale=Math.max(w/previewImage.getWidth(),h/previewImage.getHeight());float bw=previewImage.getWidth()*scale,bh=previewImage.getHeight()*scale;p.setAlpha(t.opacity()*255/100);c.drawBitmap(previewImage,null,new RectF((w-bw)/2,(h-bh)/2,(w+bw)/2,(h+bh)/2),p);p.setColor(Color.BLACK);p.setAlpha(t.dim()*t.opacity()*255/10000);c.drawRect(0,0,w,h,p);p.setAlpha(255);c.restoreToCount(save);}float x=dp(18),y=dp(26),tw=(w-dp(54))/2,th=dp(64);p.setColor(t.activeBackground()!=0?t.activeBackground():a.getColor(R.color.primary));if(t.twoTone()!=0)p.setShader(new LinearGradient(x,y,x+tw,y+th,t.accent(),t.secondAccent(),Shader.TileMode.CLAMP));c.drawRoundRect(x,y,x+tw,y+th,dp(20),dp(20),p);p.setShader(null);p.setColor(t.inactiveBackground()!=0?t.inactiveBackground():0xff48474f);c.drawRoundRect(x+tw+dp(18),y,w-x,y+th,dp(20),dp(20),p);p.setTextSize(dp(16));p.setColor(t.activeIcon()!=0?t.activeIcon():0xff202028);c.drawText("Wi-Fi",x+dp(15),y+dp(38),p);p.setColor(t.inactiveIcon()!=0?t.inactiveIcon():0xffeeeeee);c.drawText("Bluetooth",x+tw+dp(30),y+dp(38),p);p.setTextSize(dp(13));p.setColor(t.primaryLabel()!=0?t.primaryLabel():0xffeeeeee);c.drawText("Main label",x,h-dp(34),p);p.setColor(t.secondaryLabel()!=0?t.secondaryLabel():0xffbab8c5);c.drawText("Secondary label",x,h-dp(14),p);}};previews.add(view);parent.addView(view,new LinearLayout.LayoutParams(-1,dp(158)));parent.addView(text("Draft preview · press Apply on this page to apply",13));}
 private int get(int key){QsTheme t=read.get();return switch(key){case 0->t.activeBackground();case 1->t.inactiveBackground();case 2->t.activeIcon();case 3->t.inactiveIcon();case 4->t.primaryLabel();case 5->t.secondaryLabel();case 7->t.accent();case 8->t.secondAccent();case 10->t.headerColor();case 15->t.clockColor();case 16->t.dateColor();case 17->t.statusColor();case 23->t.batteryTextColor();case 24->t.activeNeon();case 25->t.inactiveNeon();case 26->t.neonIntensity();default->throw new IllegalArgumentException();};}
 private void color(LinearLayout p,String title,int key,boolean nativeOption){
  LinearLayout row=new LinearLayout(a);row.setGravity(android.view.Gravity.CENTER_VERTICAL);row.setMinimumHeight(dp(52));p.addView(row,new LinearLayout.LayoutParams(-1,-2));
  TextView name=text(title,14);row.addView(name,new LinearLayout.LayoutParams(0,-2,1));
  MaterialButton b=new MaterialButton(a);b.setCornerRadius(dp(14));b.setAllCaps(false);b.setTag("qs-color:"+key);b.setMinWidth(dp(88));b.setInsetTop(dp(4));b.setInsetBottom(dp(4));b.setStrokeWidth(dp(1));b.setStrokeColor(android.content.res.ColorStateList.valueOf(a.getColor(R.color.surface_container_high)));b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.TRANSPARENT));b.setTextColor(a.getColor(R.color.primary));row.addView(b,new LinearLayout.LayoutParams(-2,dp(44)));labels.add(()->{b.setText(get(key)==0?"Native":ClockColorPolicy.hex(get(key)));b.setContentDescription("Choose "+title+", "+b.getText());});b.setOnClickListener(v->QsColorPickerDialog.show(a,title,get(key)==0?a.getColor(R.color.primary):get(key),value->change(key,value)));
  if(nativeOption){MaterialButton reset=new MaterialButton(a);reset.setText("↺");reset.setTextSize(20);reset.setMinWidth(0);reset.setMinimumWidth(0);reset.setPadding(0,0,0,0);reset.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.TRANSPARENT));reset.setTextColor(a.getColor(R.color.on_surface_variant));reset.setContentDescription("Use native "+title);reset.setOnClickListener(v->change(key,0));row.addView(reset,new LinearLayout.LayoutParams(dp(48),dp(48)));}
 }

 private void toggle(LinearLayout p,String title,int key,boolean checked){MaterialSwitch v=new MaterialSwitch(a);v.setText(title);v.setChecked(checked);p.addView(v);v.setOnCheckedChangeListener((b,value)->change(key,value?1:0));}
 private void slider(LinearLayout p,String title,int key,int value,int min,int max){if(p.getChildCount()>0){View line=new View(a);line.setBackgroundColor(0x334f4d58);p.addView(line,new LinearLayout.LayoutParams(-1,dp(1)));}TextView label=text(title+"  ·  "+value+"%",15);label.setPadding(0,dp(12),0,0);p.addView(label);Slider slider=new Slider(a);slider.setValueFrom(min);slider.setValueTo(max);slider.setStepSize(1);slider.setValue(value);slider.setTag("qs-theme-slider:"+key);p.addView(slider);slider.addOnChangeListener((s,n,user)->{if(user){label.setText(title+"  ·  "+(int)n+"%");change(key,(int)n);}});}
 void header(LinearLayout p){
  MaterialButton font=button(p,"Clock font");font.setTag("qs-header-font");font.setOnClickListener(v->chooseClockFont.run());labels.add(()->font.setText("Clock font · "+LockClockFonts.FACES[read.get().clockFont()].name()));
  TextView style=text("Clock style",16);style.setPadding(dp(4),dp(14),dp(4),dp(14));style.setClickable(true);style.setFocusable(true);style.setTag("qs-header-clock-choice");p.addView(style);labels.add(()->style.setText("Clock style · "+QsClockRenderer.NAMES[read.get().clockStyle()]+"  ›"));style.setOnClickListener(v->new com.google.android.material.dialog.MaterialAlertDialogBuilder(a).setTitle("Clock style").setSingleChoiceItems(QsClockRenderer.NAMES,read.get().clockStyle(),(dialog,which)->{change(22,which);dialog.dismiss();}).setNegativeButton(android.R.string.cancel,null).show());
  p.addView(text("QS clock & date",20));color(p,"Clock color",15,true);slider(p,"Clock size",18,read.get().clockScale(),70,130);color(p,"Date color",16,true);slider(p,"Date size",19,read.get().dateScale(),70,130);
  p.addView(text("QS status icons",20));p.addView(text("Uses your applied status-bar icon pack, battery, Wi-Fi and signal styles. These controls adjust the header tint and visual size.",14));color(p,"Status icon color",17,true);color(p,"Battery percentage text color",23,true);slider(p,"Status icon size",20,read.get().statusScale(),70,130);p.addView(text("Applies only inside the QS header. Visibility stays managed by System UI. Large sizes may clip inside native bounds.",14));refresh();
 }
 private void effectChoice(LinearLayout parent,boolean active){
  String title=active?"Active tile color effect":"Inactive tile color effect";
  String[] names=active?new String[]{"Native","Solid","Two-color gradient","Neon glow","Dual neon glow"}:new String[]{"Native","Solid","Neon glow","Dual neon glow"};
  int[] values=active?new int[]{0,1,2,3,4}:new int[]{0,1,3,4};
  TextView b=text(title,16);b.setPadding(dp(4),dp(14),dp(4),dp(14));b.setClickable(true);b.setFocusable(true);parent.addView(b);b.setTag(active?"qs-active-effect":"qs-inactive-effect");
  Runnable update=()->{int selected=QsColorEffects.selected(read.get(),active),i=0;while(i<values.length-1&&values[i]!=selected)i++;b.setText(title+" · "+names[i]);};
  labels.add(update);
  b.setOnClickListener(v->{int selected=QsColorEffects.selected(read.get(),active),i=0;while(i<values.length-1&&values[i]!=selected)i++;
   new com.google.android.material.dialog.MaterialAlertDialogBuilder(a).setTitle(title).setSingleChoiceItems(names,i,(dialog,which)->{save.accept(QsColorEffects.select(read.get(),active,values[which]));refresh();dialog.dismiss();}).setNegativeButton(android.R.string.cancel,null).show();});
 }
 private LinearLayout group(LinearLayout parent){LinearLayout group=new LinearLayout(a);group.setOrientation(LinearLayout.VERTICAL);parent.addView(group);return group;}
 void colors(LinearLayout p){tileColors(p);iconColors(p);labelColors(p);}
 void tileColors(LinearLayout p){
  p.addView(text("Active tiles",20));effectChoice(p,true);
  LinearLayout activeSolid=group(p);color(activeSolid,"Active color",0,true);
  LinearLayout activeGradient=group(p);color(activeGradient,"First active color",7,false);
  LinearLayout activeSecond=group(p);color(activeSecond,"Second color",8,false);
  labels.add(()->{int effect=QsColorEffects.selected(read.get(),true);boolean gradient=read.get().twoTone()!=0&&effect!=QsColorEffects.NATIVE&&effect!=QsColorEffects.SOLID;activeSolid.setVisibility(effect!=QsColorEffects.NATIVE&&!gradient?View.VISIBLE:View.GONE);activeGradient.setVisibility(gradient?View.VISIBLE:View.GONE);activeSecond.setVisibility(gradient||effect==QsColorEffects.DUAL_NEON?View.VISIBLE:View.GONE);});
  p.addView(text("Inactive tiles",20));effectChoice(p,false);
  LinearLayout inactiveColor=group(p);color(inactiveColor,"Inactive color",1,true);
  labels.add(()->inactiveColor.setVisibility(QsColorEffects.selected(read.get(),false)==QsColorEffects.NATIVE?View.GONE:View.VISIBLE));
  LinearLayout inactiveSecond=group(p);color(inactiveSecond,"Second color",8,false);
  labels.add(()->inactiveSecond.setVisibility(QsColorEffects.selected(read.get(),false)==QsColorEffects.DUAL_NEON?View.VISIBLE:View.GONE));
  LinearLayout glow=group(p);slider(glow,"Glow intensity",26,read.get().neonIntensity(),0,100);slider(glow,"Tile fill opacity",27,read.get().neonOpacity(),0,100);
  glow.addView(text("The second color is shared by gradients and dual neon. Glow can be combined with your selected tile style.",14));
  labels.add(()->glow.setVisibility(read.get().activeNeon()!=0||read.get().inactiveNeon()!=0?View.VISIBLE:View.GONE));
  refresh();
 }
 void iconColors(LinearLayout p){color(p,"Active icon color",2,true);color(p,"Inactive icon color",3,true);p.addView(text("Unavailable tiles keep their native colors.",14));refresh();}
 void labelColors(LinearLayout p){color(p,"Primary label color",4,true);color(p,"Secondary label color",5,true);refresh();}
 void background(LinearLayout p){shade(p);upperBackground(p);}
 void shade(LinearLayout p){slider(p,"Shade tint opacity",29,read.get().shadeOpacity(),0,100);slider(p,"Backdrop blur strength",28,read.get().shadeBlur(),0,100);
  LinearLayout glass=group(p);glass.setTag("qs-glass-options");glass.addView(text("Glass tiles",20));
  slider(glass,"Glass opacity",30,read.get().glassOpacity(),0,100);
  slider(glass,"Glass tint strength",31,read.get().glassTint(),0,100);
  slider(glass,"Edge highlight",32,read.get().glassHighlight(),0,100);
  slider(glass,"Reflection",33,read.get().glassReflection(),0,100);
  slider(glass,"Glass depth",34,read.get().glassDepth(),0,100);
  labels.add(()->glass.setVisibility(tileStyle.getAsInt()==8?View.VISIBLE:View.GONE));refresh();}
 void upperBackground(LinearLayout p){
  toggle(p,"Enable upper QS background",9,read.get().header()!=0);LinearLayout options=group(p);options.setTag("qs-upper-background-options");labels.add(()->options.setVisibility(read.get().header()!=0?View.VISIBLE:View.GONE));color(options,"Background color",10,false);
  TextView imageRow=text("Background image",15);imageRow.setPadding(0,dp(12),0,dp(12));imageRow.setClickable(true);imageRow.setFocusable(true);imageRow.setTag("qs-image-choice");options.addView(imageRow);
  labels.add(()->imageRow.setText("Background image  ·  "+(read.get().image().isEmpty()?"None":"Custom")+"  ›"));
  imageRow.setOnClickListener(v->new com.google.android.material.dialog.MaterialAlertDialogBuilder(a).setTitle("Background image").setItems(new String[]{"Choose image","Use solid background"},(dialog,which)->{if(which==0)pick.run();else{save.accept(read.get().withImage(""));refresh();}}).setNegativeButton(android.R.string.cancel,null).show());
  slider(options,"Background opacity",12,read.get().opacity(),0,100);slider(options,"Dark overlay",13,read.get().dim(),0,100);slider(options,"Upper area height",14,read.get().height(),10,80);refresh();
 }
}
