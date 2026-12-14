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
import java.io.*;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;

public class MainActivity extends Activity {
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Handler ui = new Handler(Looper.getMainLooper());
    private TextView text;
    private Button refresh, share;
    private String report = "";
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(32,24,32,24);
        root.setBackgroundColor(Color.rgb(18,22,30));
        TextView title = new TextView(this);
        title.setText("HDR10 AutoFix | Diagnostics");
        title.setTextSize(26); title.setTextColor(Color.WHITE);
        root.addView(title);
        LinearLayout buttons = new LinearLayout(this);
        refresh = new Button(this); refresh.setText("Refresh logs");
        share = new Button(this); share.setText("Share report"); share.setEnabled(false);
        buttons.addView(refresh); buttons.addView(share); root.addView(buttons);
        ScrollView scroll = new ScrollView(this); scroll.setFocusable(true);
        text = new TextView(this); text.setTextColor(Color.LTGRAY); text.setTextSize(15);
        text.setTypeface(Typeface.MONOSPACE); text.setTextIsSelectable(true);
        scroll.addView(text); root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        setContentView(root);
        refresh.setOnClickListener(v -> load());
        share.setOnClickListener(v -> {
            Intent send = new Intent(Intent.ACTION_SEND);
            send.setType("text/plain"); send.putExtra(Intent.EXTRA_TEXT, report);
            startActivity(Intent.createChooser(send,"Share diagnostics"));
        });
        refresh.requestFocus(); load();
    }
    private void load() {
        refresh.setEnabled(false); share.setEnabled(false);
        text.setText("Reading diagnostics. Approve the Magisk root request if prompted.");
        worker.execute(() -> {
            String result;
            try {
                // Fixed command only, no user input. Read-only diagnostics.
                Process p = new ProcessBuilder("su","-c",
                    "cat /data/adb/modules/onn_hdr10_autofix/module.prop; echo; cat /sys/class/amhdmitx/amhdmitx0/hdmi_hdr_status; echo; cat /sys/class/amdolby_vision/src_format; echo; tail -150 /data/adb/onn_hdr10_autofix/monitor.log")
                    .redirectErrorStream(true).start();
                ByteArrayOutputStream buf = new ByteArrayOutputStream();
                try (InputStream in = p.getInputStream()) {
                    byte[] block = new byte[4096]; int n;
                    while ((n=in.read(block))!=-1 && buf.size()<131072) buf.write(block,0,n);
                }
                int code=p.waitFor();
                result=buf.toString("UTF-8").replace("\r","");
                if(code!=0) result="Unable to read module logs. Check root access and installation.\n"+result;
            } catch(Exception e) { result="Diagnostics unavailable: "+e.getMessage(); }
            final String value=result;
            ui.post(() -> { if(isDestroyed()) return; report=value; text.setText(value); refresh.setEnabled(true); share.setEnabled(true); });
        });
    }
    @Override protected void onDestroy() { worker.shutdownNow(); super.onDestroy(); }
}
