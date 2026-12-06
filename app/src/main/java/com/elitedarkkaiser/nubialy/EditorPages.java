package com.elitedarkkaiser.nubialy;
import android.app.Activity;
import android.view.*;
import android.widget.*;
import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.tabs.TabLayout;
import java.util.*;
/** One editor, visible tabs, one draft/worker and fixed scoped actions. */
final class EditorPages {
 private record Panel(String section,String page,String title,View view){}
 private final AppCompatActivity activity;private final MaterialToolbar toolbar;private final ScrollView scroll;
 private final List<Panel> panels=new ArrayList<>();private final Map<String,Integer> positions=new HashMap<>();
 private String section="status_bar",page="",title="Clock";private Runnable changed=()->{};private TabLayout tabs;private boolean selecting;private LinearLayout previewHost;private com.airbnb.lottie.LottieAnimationView qsIllustration;private View footer;
 void onChange(Runnable callback){changed=callback;changed.run();}String title(){return title;}String section(){return section;}String page(){return page;}
 EditorPages(AppCompatActivity activity,MaterialToolbar toolbar,ScrollView scroll){this.activity=activity;this.toolbar=toolbar;this.scroll=scroll;toolbar.setNavigationOnClickListener(v->back());activity.getOnBackPressedDispatcher().addCallback(activity,new OnBackPressedCallback(true){@Override public void handleOnBackPressed(){back();}});}
 private void back(){if((section.equals("quick_settings")||section.equals("notifications"))&&!page.equals("tab_main")){show(section,"tab_main");return;}activity.finish();}
 void register(String section,String page,String title,View view){panels.add(new Panel(section,page,title,view));}
 void show(String section,String requested){positions.put(this.section+":"+page,scroll.getScrollY());if(panels.stream().noneMatch(p->p.section.equals(section))){if(!panels.isEmpty())show(panels.get(0).section,"");return;}this.section=section;page=EditorNavigation.tab(section,requested);boolean qs=section.equals("quick_settings"),qsMain=qs&&page.equals("tab_main"),notification=section.equals("notifications"), notificationMain=notification&&page.equals("tab_main"),modern=qs||notification;String area=switch(section){case "launcher"->"Launcher";case "lock_screen"->"Lock screen";case "quick_settings"->"Quick Settings";case "volume"->"Volume";case "notifications"->"Notifications";case "power_menu"->"Power menu";default->"Status bar";};
  for(Panel p:panels)p.view.setVisibility(p.section.equals(section)&&((!modern&&p.page.equals("preview"))||(qsMain&&(p.page.equals("color_route")||p.page.equals("layout_route")||p.page.equals("brightness_route")||p.page.equals("header_route")||p.page.equals("presets")))||(notificationMain&&p.page.equals("notification_style_route"))||EditorNavigation.contains(section,page,p.page))?View.VISIBLE:View.GONE);
  if(previewHost!=null){previewHost.setVisibility(modern?View.GONE:View.VISIBLE);previewHost.removeAllViews();for(Panel p:panels)if(!modern&&p.section.equals(section)&&p.page.equals("preview")){detach(p.view);LinearLayout.LayoutParams frame=new LinearLayout.LayoutParams(-1,-2);frame.setMargins(dp(16),dp(4),dp(16),dp(8));previewHost.addView(p.view,frame);}}
  if(scroll.getChildCount()>0&&scroll.getChildAt(0) instanceof LinearLayout body){body.setPadding(dp(16),0,dp(16),dp(16));
   if(qsIllustration!=null){detach(qsIllustration);qsIllustration.cancelAnimation();}
   if(qsMain){if(qsIllustration==null){qsIllustration=new com.airbnb.lottie.LottieAnimationView(activity);qsIllustration.setAnimation(R.raw.rising_qs_illustration);qsIllustration.setRepeatCount(com.airbnb.lottie.LottieDrawable.INFINITE);qsIllustration.setContentDescription("Quick Settings illustration");qsIllustration.setTag("qs-rising-illustration");}LinearLayout.LayoutParams art=new LinearLayout.LayoutParams(-1,dp(170));body.addView(qsIllustration,art);qsIllustration.playAnimation();}
   String[] order=qsMain?new String[]{"background","color_route","style","tiles","iconpacks","layout_route","brightness_route","header_route","presets"}:notificationMain?new String[]{"notification_style_route","behavior","icons"}:EditorNavigation.scopes(section,page);
   for(String scope:order)for(Panel p:panels)if(p.section.equals(section)&&p.page.equals(scope)){detach(p.view);body.addView(p.view);}}

  for(String[] t:EditorNavigation.tabs(section))if(t[0].equals(page))title=t[1];toolbar.setTitle((qs&&!qsMain)||(notification&&!notificationMain)?title:area);
  if(footer!=null)footer.setVisibility(modern?View.GONE:View.VISIBLE);if(toolbar.getMenu()!=null)for(int i=0;i<toolbar.getMenu().size();i++){android.view.MenuItem item=toolbar.getMenu().getItem(i);if(item.getTitle().equals("Restore Quick Settings"))item.setVisible(qs);if(item.getTitle().equals("Restore Notifications"))item.setVisible(notification);}
  if(tabs!=null){tabs.setVisibility(modern?View.GONE:View.VISIBLE);selecting=true;tabs.removeAllTabs();for(String[] t:EditorNavigation.tabs(section))tabs.addTab(tabs.newTab().setText(t[1]).setTag(t[0]),t[0].equals(page));selecting=false;}
  changed.run();int y=positions.getOrDefault(section+":"+page,0);scroll.post(()->scroll.scrollTo(0,y));
 }
 private static void detach(View v){if(v.getParent() instanceof ViewGroup p)p.removeView(v);}
 void layout(MaterialButton apply,MaterialButton restore,TextView status,View diagnostics){
  if(diagnostics instanceof ViewGroup group){ViewGroup help=group;if(group.getChildCount()==1&&group.getChildAt(0) instanceof LinearLayout inner)help=inner;LinearLayout notes=new LinearLayout(activity);notes.setOrientation(LinearLayout.VERTICAL);for(Panel panel:panels)if(panel.section.equals(section)&&!panel.page.isEmpty()&&!panel.page.equals("preview"))collectHelp(panel.view,notes);help.addView(notes);}
  detach(scroll);detach(toolbar);detach(apply);detach(restore);detach(status);detach(diagnostics);
  LinearLayout root=new LinearLayout(activity);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(activity.getColor(R.color.background));
  androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(scroll,null);scroll.setPadding(0,0,0,0);
  activity.setContentView(root);root.addView(toolbar,new LinearLayout.LayoutParams(-1,-2));
  previewHost=new LinearLayout(activity);previewHost.setOrientation(LinearLayout.VERTICAL);previewHost.setTag("editor-preview-host");root.addView(previewHost,new LinearLayout.LayoutParams(-1,-2));
  tabs=new TabLayout(activity);tabs.setTag("editor-tabs");tabs.setTabMode(TabLayout.MODE_SCROLLABLE);tabs.setBackgroundResource(R.drawable.editor_tab_background);tabs.setSelectedTabIndicatorHeight(dp(3));tabs.setTabIndicatorFullWidth(false);tabs.setTabGravity(TabLayout.GRAVITY_START);tabs.setTabTextColors(activity.getColor(R.color.editor_tab_text),activity.getColor(R.color.editor_tab_selected));tabs.setSelectedTabIndicatorColor(activity.getColor(R.color.editor_tab_accent));root.addView(tabs,new LinearLayout.LayoutParams(-1,-2));
  tabs.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener(){public void onTabSelected(TabLayout.Tab t){if(!selecting)show(section,(String)t.getTag());}public void onTabUnselected(TabLayout.Tab t){}public void onTabReselected(TabLayout.Tab t){}});
  root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));LinearLayout footer=new LinearLayout(activity);this.footer=footer;footer.setTag("editor-actions");footer.setOrientation(LinearLayout.VERTICAL);footer.setPadding(dp(16),dp(4),dp(16),dp(8));footer.setBackgroundColor(activity.getColor(R.color.surface));status.setTextSize(12);status.setMaxLines(2);status.setEllipsize(android.text.TextUtils.TruncateAt.END);footer.addView(status,new LinearLayout.LayoutParams(-1,-2));LinearLayout row=new LinearLayout(activity);row.setGravity(Gravity.CENTER_VERTICAL);restore.setBackgroundTintList(android.content.res.ColorStateList.valueOf(android.graphics.Color.TRANSPARENT));restore.setStrokeColor(android.content.res.ColorStateList.valueOf(activity.getColor(R.color.primary)));restore.setStrokeWidth(dp(1));restore.setTextColor(activity.getColor(R.color.primary));restore.setCornerRadius(dp(22));apply.setCornerRadius(dp(22));row.addView(restore,new LinearLayout.LayoutParams(0,-2,1));LinearLayout.LayoutParams ap=new LinearLayout.LayoutParams(0,-2,1);ap.leftMargin=dp(12);row.addView(apply,ap);footer.addView(row);root.addView(footer);
  toolbar.getMenu().add("Restore Quick Settings").setShowAsAction(android.view.MenuItem.SHOW_AS_ACTION_NEVER);
  toolbar.getMenu().add("Restore Notifications").setShowAsAction(android.view.MenuItem.SHOW_AS_ACTION_NEVER);
  toolbar.getMenu().add("Dashboard").setIcon(R.drawable.ic_editor_home).setShowAsAction(android.view.MenuItem.SHOW_AS_ACTION_IF_ROOM);toolbar.getMenu().add("Help & diagnostics").setIcon(android.R.drawable.ic_menu_info_details).setShowAsAction(android.view.MenuItem.SHOW_AS_ACTION_IF_ROOM);
  toolbar.setOnMenuItemClickListener(item->{if(item.getTitle().equals("Restore Quick Settings")||item.getTitle().equals("Restore Notifications")){restore.performClick();return true;}if(item.getTitle().equals("Dashboard")){activity.finish();return true;}detach(diagnostics);ScrollView body=new ScrollView(activity);body.addView(diagnostics);new com.google.android.material.dialog.MaterialAlertDialogBuilder(activity).setTitle("Help & diagnostics").setView(body).setPositiveButton("Close",null).show();return true;});
  androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(root,(v,insets)->{var bars=insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.systemBars());v.setPadding(bars.left,bars.top,bars.right,bars.bottom);return insets;});show(section,page);
 }
 private void collectHelp(View view,LinearLayout notes){if(view instanceof TextView t&&view.getClass()==TextView.class&&t.getTag()==null&&t.getText().length()>180&&t.getTextSize()/activity.getResources().getDisplayMetrics().scaledDensity<=15){detach(t);notes.addView(t);return;}if(view instanceof ViewGroup group){List<View> children=new ArrayList<>();for(int i=0;i<group.getChildCount();i++)children.add(group.getChildAt(i));for(View child:children)collectHelp(child,notes);}}
 private int dp(int n){return PersonalizationUi.dp(activity,n);}
}
