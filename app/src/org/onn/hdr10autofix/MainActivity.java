package org.onn.hdr10autofix;
import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.graphics.Color;
import android.graphics.Typeface;
import android.content.Intent;
import android.widget.*;
import android.view.ViewGroup;
import android.view.Gravity;
import java.io.*;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;

public class MainActivity extends Activity {
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Handler ui = new Handler(Looper.getMainLooper());
    private TextView text;
    private Button refresh, share, live;
    private boolean auto = false, busy = false;
    private final Runnable tick = this::refreshTick;
    private void refreshTick() {
        if (auto && !isDestroyed()) {
            if (!busy) load();
            ui.postDelayed(tick, 5000);
        }
    }
    private String report = "";
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(32,24,32,24);
        root.setBackgroundColor(Color.rgb(18,22,30));
        TextView title = new TextView(this);
        title.setText("HDR10 AutoFix");
        title.setTextSize(26); title.setTextColor(Color.WHITE);
        root.addView(title);
        LinearLayout buttons = new LinearLayout(this);
        refresh = new Button(this); refresh.setText("Refresh logs");
        share = new Button(this); share.setText("Share report"); share.setEnabled(false);
        live = new Button(this); live.setText("Live: off");
        buttons.addView(refresh); buttons.addView(live); buttons.addView(share); root.addView(buttons);
        ScrollView scroll = new ScrollView(this); scroll.setFocusable(true);
        text = new TextView(this); text.setTextColor(Color.LTGRAY); text.setTextSize(15);
        text.setTypeface(Typeface.MONOSPACE); text.setTextIsSelectable(true);
        scroll.addView(text); root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        setContentView(root);
        refresh.setOnClickListener(v -> load());
        live.setOnClickListener(v -> { auto = !auto; live.setText(auto ? "Live: on" : "Live: off"); ui.removeCallbacks(tick); if (auto) ui.post(tick); });
        share.setOnClickListener(v -> {
            Intent send = new Intent(Intent.ACTION_SEND);
            send.setType("text/plain"); send.putExtra(Intent.EXTRA_TEXT, report);
            startActivity(Intent.createChooser(send,"Share diagnostics"));
        });
        refresh.requestFocus(); load();
    }
    private void load() {
        if (busy) return;
        busy = true;
        refresh.setEnabled(false); share.setEnabled(false);
        if (!auto || report.isEmpty()) text.setText("Reading diagnostics. Approve the Magisk root request if prompted.");
        worker.execute(() -> {
            String result;
            try {
                // Fixed command only, no user input. Read-only diagnostics.
                Process p = new ProcessBuilder("su","-c",
                    "test $(id -u) = 0 || exit 77; test -r /data/adb/modules/onn_hdr10_autofix/module.prop || exit 78; test -r /data/adb/onn_hdr10_autofix/monitor.log || exit 79; echo Root: granted; cat /data/adb/modules/onn_hdr10_autofix/module.prop; echo; echo HDMI output:; cat /sys/class/amhdmitx/amhdmitx0/hdmi_hdr_status; echo; echo Source:; cat /sys/class/amdolby_vision/src_format; echo; echo Successful recoveries in current log:; grep -F '[OK]' /data/adb/onn_hdr10_autofix/monitor.log | grep -c 'HDMI output:'; echo; tail -150 /data/adb/onn_hdr10_autofix/monitor.log")
                    .redirectErrorStream(true).start();
                ByteArrayOutputStream buf = new ByteArrayOutputStream();
                try (InputStream in = p.getInputStream()) {
                    byte[] block = new byte[4096]; int n;
                    while ((n=in.read(block))!=-1 && buf.size()<131072) buf.write(block,0,n);
                }
                int code=p.waitFor();
                result=buf.toString("UTF-8").replace("\r","");
                if(code!=0) result="Unable to read diagnostics (exit "+code+"). In Magisk > Superuser, grant HDR10 AutoFix root access, then select Refresh. If access is granted, verify the module is active and rebooted.\n"+result;
            } catch(Exception e) { result="Diagnostics unavailable: "+e.getMessage(); }
            final String value=result;
            ui.post(() -> { if(isDestroyed()) return; busy=false; report=value; text.setText(value); refresh.setEnabled(true); share.setEnabled(value.startsWith("Root: granted")); });
        });
    }
    @Override protected void onStop() { auto=false; live.setText("Live: off"); ui.removeCallbacks(tick); super.onStop(); }
    @Override protected void onDestroy() { ui.removeCallbacks(tick); worker.shutdownNow(); super.onDestroy(); }
}
