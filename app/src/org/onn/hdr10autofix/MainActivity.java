package org.onn.hdr10autofix;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.ContentValues;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import java.nio.charset.StandardCharsets;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;
import java.io.*;
import java.util.concurrent.*;

public class MainActivity extends Activity {
    private static final int BG=0xff151b23, CARD=0xff202b36, CONTROL=0xff293a49;
    private static final int INK=0xffedf3f8, MUTED=0xffa8b8c6, ACCENT=0xffa3e2d7, DARK=0xff10292b;
    private static final String PATH="/data/adb/modules/onn_hdr10_autofix";
    private static final String SNAPSHOT="test $(id -u) = 0 || exit 77; echo ROOT_GRANTED; "
        +"test -r "+PATH+"/status.sh || exit 78; sh "+PATH+"/status.sh";
    private final ExecutorService worker=Executors.newSingleThreadExecutor(), reader=Executors.newSingleThreadExecutor();
    private final Handler ui=new Handler(Looper.getMainLooper());
    private final Runnable tick=this::refreshTick;
    private LinearLayout overview, logs;
    private TextView source,output,success,failure,service,last,detail,notice,logText,rootStatus,logNotice;
    private Button overviewTab,logsTab,refresh,manual,live,share,logRefresh,logShare,logSave,logReset;
    private ScrollView logScroll;
    private boolean auto,busy,rootGranted,showingLogs,resumed;
    private Diagnostics snapshot;
    private String report="";
    private volatile Process activeProcess;

    private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private GradientDrawable shape(int color,int radius,int stroke){
        GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));
        if(stroke!=0)d.setStroke(dp(2),stroke);return d;
    }
    private TextView text(String value,int size,int color){
        TextView t=new TextView(this);t.setText(value);t.setTextSize(size);t.setTextColor(color);
        t.setIncludeFontPadding(false);return t;
    }
    private LinearLayout column(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private void add(LinearLayout p,View v,int gap){
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(gap);p.addView(v,lp);
    }
    private Button button(String title){
        Button b=new Button(this);b.setId(View.generateViewId());b.setText(title);b.setAllCaps(false);
        b.setTextSize(16);b.setMinHeight(dp(44));b.setMinimumHeight(dp(44));b.setPadding(dp(10),dp(7),dp(10),dp(7));
        b.setStateListAnimator(null);
        StateListDrawable states=new StateListDrawable();
        states.addState(new int[]{android.R.attr.state_focused},shape(ACCENT,9,0));
        states.addState(new int[]{android.R.attr.state_selected},shape(CONTROL,9,ACCENT));
        states.addState(new int[]{},shape(CONTROL,9,0));b.setBackground(states);
        b.setTextColor(new ColorStateList(new int[][]{new int[]{android.R.attr.state_focused},new int[]{}},new int[]{DARK,INK}));
        b.setFocusable(true);return b;
    }
    private TextView metric(LinearLayout row,String title){
        LinearLayout card=column();card.setBackground(shape(CARD,12,0));card.setPadding(dp(12),dp(10),dp(12),dp(10));
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-1,1);p.rightMargin=dp(8);row.addView(card,p);
        add(card,text(title,14,MUTED),0);TextView v=text("—",20,INK);v.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        v.setSingleLine(true);v.setEllipsize(android.text.TextUtils.TruncateAt.END);
        v.setAutoSizeTextTypeUniformWithConfiguration(13,20,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        add(card,v,6);return v;
    }
    private LinearLayout row(LinearLayout p){
        LinearLayout l=new LinearLayout(this);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(78));lp.topMargin=dp(8);
        p.addView(l,lp);return l;
    }
    private LinearLayout panel(LinearLayout p,int weight,boolean side){
        LinearLayout l=column();LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-1,weight);
        if(side)lp.leftMargin=dp(14);p.addView(l,lp);return l;
    }
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        LinearLayout base=column();base.setBackgroundColor(BG);base.setPadding(dp(30),dp(20),dp(30),dp(16));
        LinearLayout header=new LinearLayout(this);header.setGravity(Gravity.CENTER_VERTICAL);
        header.addView(text("HDR10 AutoFix",29,INK),new LinearLayout.LayoutParams(0,-2,1));
        rootStatus=text("Checking root…",14,MUTED);header.addView(rootStatus);add(base,header,0);
        LinearLayout tabs=new LinearLayout(this);overviewTab=button("Overview");logsTab=button("Recovery log");
        for(Button b:new Button[]{overviewTab,logsTab}){
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(154),dp(44));lp.rightMargin=dp(8);tabs.addView(b,lp);
        }
        overviewTab.setNextFocusRightId(logsTab.getId());logsTab.setNextFocusLeftId(overviewTab.getId());add(base,tabs,12);
        FrameLayout pages=new FrameLayout(this);overview=new LinearLayout(this);logs=new LinearLayout(this);
        pages.addView(overview,new FrameLayout.LayoutParams(-1,-1));pages.addView(logs,new FrameLayout.LayoutParams(-1,-1));
        base.addView(pages,new LinearLayout.LayoutParams(-1,0,1));
        buildOverview();buildLogs();add(base,text("Arrows and OK to navigate  •  Back to return",13,MUTED),8);
        setContentView(base);
        overviewTab.setOnClickListener(v->showPage(false));logsTab.setOnClickListener(v->showPage(true));
        overviewTab.setOnKeyListener((v,k,e)->switchTab(k,e,false));
        logsTab.setOnKeyListener((v,k,e)->switchTab(k,e,true));
        showPage(false);overviewTab.requestFocus();notice.setText("Approve the Magisk superuser request.");
        ui.post(()->load(true,false));
    }
    private boolean switchTab(int key,KeyEvent e,boolean isLog){
        if(e.getAction()!=KeyEvent.ACTION_DOWN)return false;
        if(!isLog&&key==KeyEvent.KEYCODE_DPAD_RIGHT){showPage(true);logsTab.requestFocus();return true;}
        if(isLog&&key==KeyEvent.KEYCODE_DPAD_LEFT){showPage(false);overviewTab.requestFocus();return true;}
        return false;
    }
    private void buildOverview(){
        LinearLayout info=panel(overview,65,false), actions=panel(overview,35,true);
        LinearLayout r=row(info);source=metric(r,"Video source");output=metric(r,"HDMI output");
        r=row(info);success=metric(r,"Successful recoveries");failure=metric(r,"Failed recoveries");
        service=text("Monitor: checking…",18,ACCENT);add(info,service,13);
        last=text("Last recovery (retained logs): —",15,MUTED);add(info,last,8);
        detail=text("Reading display state…",14,MUTED);add(info,detail,8);
        refresh=button("Refresh status");manual=button("Attempt recovery");live=button("Live refresh: off");share=button("Share diagnostics");
        for(Button b:new Button[]{refresh,manual,live,share})add(actions,b,7);
        notice=text("",14,MUTED);add(actions,notice,10);
        wire(overviewTab,refresh,manual,live,share);overviewTab.setNextFocusDownId(refresh.getId());
        refresh.setOnClickListener(v->load(!rootGranted,false));manual.setOnClickListener(v->confirmRepair());
        live.setOnClickListener(v->toggleLive());share.setOnClickListener(v->shareReport());
    }
    private void buildLogs(){
        logs.setPadding(0,dp(12),0,0);
        logScroll=new ScrollView(this);logScroll.setId(View.generateViewId());logScroll.setFocusable(true);
        logScroll.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);logScroll.setFillViewport(true);
        StateListDrawable bg=new StateListDrawable();bg.addState(new int[]{android.R.attr.state_focused},shape(CARD,10,ACCENT));
        bg.addState(new int[]{},shape(CARD,10,0));logScroll.setBackground(bg);logScroll.setPadding(dp(14),dp(12),dp(14),dp(12));
        logText=text("No logs loaded.",14,INK);logText.setTypeface(Typeface.MONOSPACE);logText.setLineSpacing(dp(3),1);
        logText.setTextIsSelectable(false);logScroll.addView(logText);
        logs.addView(logScroll,new LinearLayout.LayoutParams(0,-1,65));
        LinearLayout actions=panel(logs,35,true);logRefresh=button("Refresh logs");logShare=button("Share diagnostics");logSave=button("Save log");logReset=button("Reset log");
        add(actions,logRefresh,0);add(actions,logShare,8);add(actions,logSave,8);add(actions,logReset,8);
        logNotice=text("",14,MUTED);add(actions,logNotice,8);
        add(actions,text("Up / Down to scroll.\nRight to select an action.\nCounts include retained logs.",15,MUTED),16);
        logsTab.setNextFocusDownId(logScroll.getId());wire(logsTab,logRefresh,logShare,logSave,logReset);
        logRefresh.setNextFocusLeftId(logScroll.getId());logShare.setNextFocusLeftId(logScroll.getId());logSave.setNextFocusLeftId(logScroll.getId());logReset.setNextFocusLeftId(logScroll.getId());
        logScroll.setNextFocusUpId(logsTab.getId());logScroll.setNextFocusRightId(logRefresh.getId());
        logScroll.setOnKeyListener((v,key,event)->{
            if(event.getAction()!=KeyEvent.ACTION_DOWN)return false;
            if(key==KeyEvent.KEYCODE_DPAD_DOWN){logScroll.smoothScrollBy(0,dp(100));return true;}
            if(key==KeyEvent.KEYCODE_DPAD_UP){if(logScroll.getScrollY()<=0)logsTab.requestFocus();else logScroll.smoothScrollBy(0,-dp(100));return true;}
            return false;
        });
        logRefresh.setOnClickListener(v->load(!rootGranted,false));logShare.setOnClickListener(v->shareReport());logSave.setOnClickListener(v->load(!rootGranted,false,false,true));logReset.setOnClickListener(v->confirmReset());
    }
    private void wire(Button tab,Button... buttons){
        for(int i=0;i<buttons.length;i++){
            buttons[i].setNextFocusUpId(i==0?tab.getId():buttons[i-1].getId());
            buttons[i].setNextFocusDownId(i==buttons.length-1?buttons[i].getId():buttons[i+1].getId());
        }
    }
    private void showPage(boolean isLog){
        boolean enteringLogs=isLog&&!showingLogs;
        showingLogs=isLog;overview.setVisibility(isLog?View.GONE:View.VISIBLE);logs.setVisibility(isLog?View.VISIBLE:View.GONE);
        overviewTab.setSelected(!isLog);logsTab.setSelected(isLog);
        if(enteringLogs)logScroll.post(()->logScroll.scrollTo(0,logText.getHeight()));
    }
    private void toggleLive(){
        if(!rootGranted){load(true,false);return;}
        auto=!auto;live.setText(auto?"Live refresh: on":"Live refresh: off");
        ui.removeCallbacks(tick);if(auto)ui.post(tick);
    }
    private void stopLive(){auto=false;live.setText("Live refresh: off");ui.removeCallbacks(tick);}
    private void refreshTick(){
        if(auto&&resumed&&rootGranted&&!isDestroyed()){if(!busy)load(false,false);ui.postDelayed(tick,5000);}
    }
    private void shareReport(){
        if(busy||report.isEmpty()){Toast.makeText(this,"Refresh diagnostics first.",Toast.LENGTH_SHORT).show();return;}
        Intent send=new Intent(Intent.ACTION_SEND);send.setType("text/plain");send.putExtra(Intent.EXTRA_TEXT,report);
        send.putExtra(Intent.EXTRA_SUBJECT,Diagnostics.exportName(System.currentTimeMillis()));
        startActivity(Intent.createChooser(send,"Share diagnostics"));
    }
    // A fresh, user-initiated export. MediaStore keeps files in Downloads
    // across app updates and handles filename collisions; no storage grant needed.
    private String saveDiagnostics(String data) throws IOException {
        if(Build.VERSION.SDK_INT<29)throw new IOException("Save log requires Android 10 or later; use Share diagnostics.");
        String name=Diagnostics.exportName(System.currentTimeMillis());
        ContentValues values=new ContentValues();
        values.put(MediaStore.MediaColumns.DISPLAY_NAME,name);
        values.put(MediaStore.MediaColumns.MIME_TYPE,"text/plain");
        values.put(MediaStore.MediaColumns.RELATIVE_PATH,Environment.DIRECTORY_DOWNLOADS+"/HDR10 AutoFix");
        values.put(MediaStore.MediaColumns.IS_PENDING,1);
        Uri uri=getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,values);
        if(uri==null)throw new IOException("Could not create log file.");
        boolean complete=false;
        try{
            try(OutputStream out=getContentResolver().openOutputStream(uri,"w")){
                if(out==null)throw new IOException("Could not open log file.");
                out.write(data.getBytes(StandardCharsets.UTF_8));
            }
            ContentValues ready=new ContentValues();ready.put(MediaStore.MediaColumns.IS_PENDING,0);
            if(getContentResolver().update(uri,ready,null,null)!=1)throw new IOException("Could not finish log file.");
            complete=true;
            try(Cursor cursor=getContentResolver().query(uri,new String[]{MediaStore.MediaColumns.DISPLAY_NAME},null,null,null)){
                if(cursor!=null&&cursor.moveToFirst())name=cursor.getString(0);
            }catch(RuntimeException ignored){}
            return "Saved to Downloads/HDR10 AutoFix/"+name;
        }finally{
            if(!complete)try{getContentResolver().delete(uri,null,null);}catch(RuntimeException ignored){}
        }
    }
    private void confirmRepair(){
        if(busy)return;
        if(snapshot==null||!rootGranted||!snapshot.canRecover()){notice.setText("An enabled, running module is required.");return;}
        new AlertDialog.Builder(this).setTitle("Attempt HDR10 recovery?")
            .setMessage("Recovery runs only if the known fault is detected. The screen may briefly go black.")
            .setNegativeButton("Cancel",null).setPositiveButton("Attempt",(d,w)->load(false,true)).show();
    }
    private void confirmReset(){
        if(busy)return;
        if(snapshot==null||!rootGranted){logNotice.setText("Refresh logs and grant root first.");return;}
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Reset recovery log?")
            .setMessage("Clear retained recovery history, success and failure counts, and last success. This does not change HDR settings or stop the monitor.")
            .setNegativeButton("Cancel",null)
            .setPositiveButton("Reset",(d,w)->load(false,false,true)).create();
        dialog.show();dialog.getButton(AlertDialog.BUTTON_NEGATIVE).requestFocus();
    }
    private String runRoot(String command,int timeout) throws Exception{
        Process p=new ProcessBuilder("su","-c",command).redirectErrorStream(true).start();activeProcess=p;
        Future<String> f=reader.submit(()->{
            ByteArrayOutputStream buffer=new ByteArrayOutputStream();
            try(InputStream in=p.getInputStream()){byte[] block=new byte[4096];int n;
                while((n=in.read(block))!=-1){int room=131072-buffer.size();if(room>0)buffer.write(block,0,Math.min(n,room));}}
            return buffer.toString("UTF-8").replace("\r","");
        });
        try{if(!p.waitFor(timeout,TimeUnit.SECONDS))throw new IOException("Request timed out");return f.get(5,TimeUnit.SECONDS);}
        finally{p.destroyForcibly();f.cancel(true);activeProcess=null;}
    }
    private void load(boolean requestRoot,boolean repair){load(requestRoot,repair,false);}
    private void load(boolean requestRoot,boolean repair,boolean reset){load(requestRoot,repair,reset,false);}
    private void load(boolean requestRoot,boolean repair,boolean reset,boolean save){
        if(busy||isDestroyed()||(!requestRoot&&!rootGranted))return;busy=true;
        if(requestRoot)rootStatus.setText("Waiting for Magisk…");
        notice.setText(repair?"Checking fault…":"Refreshing…");
        if(showingLogs||reset||save)logNotice.setText(save?"Saving log…":reset?"Resetting history…":"Refreshing…");
        worker.execute(()->{
            String raw="",action="",error="";
            try{
                if(repair)action=runRoot("test $(id -u) = 0 || exit 77; sh "+PATH+"/action.sh",90);
                if(reset)action=runRoot("test $(id -u) = 0 || exit 77; sh "+PATH+"/reset-log.sh",15);
                raw=runRoot(SNAPSHOT,requestRoot?90:15);
                if(save&&raw.startsWith("ROOT_GRANTED\n")&&raw.contains("\n---LOG---\n")){
                    try{action=saveDiagnostics(raw.substring("ROOT_GRANTED\n".length()));}
                    catch(Exception ex){action="Save failed: "+(ex.getMessage()==null?"Unable to write log":ex.getMessage());}
                }
            }catch(Exception e){error=e.getMessage()==null?"Unable to read status":e.getMessage();}
            final String data=raw,result=action,problem=error;
            ui.post(()->{
                if(isDestroyed())return;busy=false;rootGranted=data.startsWith("ROOT_GRANTED\n");
                rootStatus.setText(rootGranted?"Root access granted":"Root not confirmed");rootStatus.setTextColor(rootGranted?ACCENT:MUTED);
                refresh.setText(rootGranted?"Refresh status":"Grant root access");logRefresh.setText(rootGranted?"Refresh logs":"Grant root access");
                if(rootGranted&&data.contains("\n---LOG---\n")){
                    report=data.substring("ROOT_GRANTED\n".length());snapshot=new Diagnostics(report);render(snapshot);
                    notice.setText(repair?firstLine(result):"Unavailable".equals(snapshot.get("logStatus"))&&snapshot.logs.startsWith("Log snapshot unavailable")?"Display refreshed; log unavailable.":"Status refreshed");
                    if(showingLogs||reset||save)logNotice.setText(save?(result.startsWith("Saved to ")? "Saved to Downloads/HDR10 AutoFix":result.trim().isEmpty()?"Save result unavailable.":result):reset?(result.trim().isEmpty()?"Reset result unavailable; check logs.":firstLine(result)):snapshot.logs.startsWith("Log snapshot unavailable")?"Log unavailable.":"Logs refreshed");
                    if(save)Toast.makeText(this,result.isEmpty()?"Save result unavailable.":result,Toast.LENGTH_LONG).show();
                }else{
                    snapshot=null;report="";render(new Diagnostics(""));
                    notice.setText(!problem.isEmpty()?problem:rootGranted?"Module snapshot unavailable. Update and reboot.":"Allow root in Magisk, then retry.");
                    if(showingLogs){logText.setText(notice.getText());logNotice.setText(notice.getText());}stopLive();
                }
            });
        });
    }
    private String firstLine(String value){
        String line=value.trim().split("\n",2)[0];return line.isEmpty()?"Recovery result unavailable; check logs.":line;
    }
    private void render(Diagnostics d){
        source.setText(d.sourceLabel());output.setText(d.outputLabel());success.setText(d.get("success"));failure.setText(d.get("failure"));
        service.setText("Monitor: "+d.get("service"));service.setTextColor("Running".equals(d.get("service"))?ACCENT:MUTED);
        last.setText("Last success (retained logs): "+("0".equals(d.get("success"))?"None yet":d.get("last")));
        detail.setText(d.diagnosis()+"\nHDMI link: "+d.linkLabel()+"  •  Match range: "+d.matchRangeLabel()+"\nModule "+d.get("version")+"  •  Firmware "+d.get("firmware"));
        int y=logScroll.getScrollY();
        boolean followLatest=!showingLogs||y+logScroll.getHeight()>=logText.getHeight()-dp(32);
        logText.setText(d.logs.isEmpty()?"No retained logs.":d.logs);
        logScroll.post(()->logScroll.scrollTo(0,followLatest?logText.getHeight():y));
    }
    @Override protected void onResume(){super.onResume();resumed=true;if(rootGranted&&!busy)load(false,false);}
    @Override protected void onStop(){resumed=false;stopLive();super.onStop();}
    @Override public void onBackPressed(){if(showingLogs){showPage(false);overviewTab.requestFocus();}else super.onBackPressed();}
    @Override protected void onDestroy(){
        ui.removeCallbacks(tick);Process p=activeProcess;if(p!=null)p.destroyForcibly();
        worker.shutdownNow();reader.shutdownNow();super.onDestroy();
    }
}
