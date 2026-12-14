package org.onn.hdr10autofix;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.graphics.Color;
import android.graphics.Typeface;
import android.content.Intent;
import android.view.View;
import android.widget.*;
import java.io.*;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;

public class MainActivity extends Activity {
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final ExecutorService reader = Executors.newSingleThreadExecutor();
    private final Handler ui = new Handler(Looper.getMainLooper());
    private TextView text, rootStatus;
    private Button grant, refresh, share, live;
    private boolean auto = false, busy = false, rootGranted = false;
    private volatile Process activeProcess;
    private final Runnable tick = this::refreshTick;
    private String report = "";

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(32,24,32,24);
        root.setBackgroundColor(Color.rgb(18,22,30));
        TextView title = new TextView(this);
        title.setText("HDR10 AutoFix");
        title.setTextSize(26);
        title.setTextColor(Color.WHITE);
        root.addView(title);
        rootStatus = new TextView(this);
        rootStatus.setTextSize(16);
        rootStatus.setTextColor(Color.LTGRAY);
        rootStatus.setText("Root access: not checked");
        root.addView(rootStatus);

        LinearLayout buttons = new LinearLayout(this);
        grant = new Button(this); grant.setText("Grant root access");
        refresh = new Button(this); refresh.setText("Refresh logs");
        share = new Button(this); share.setText("Share report");
        live = new Button(this); live.setText("Live: off");
        buttons.addView(grant); buttons.addView(refresh);
        buttons.addView(live); buttons.addView(share);
        root.addView(buttons);

        ScrollView scroll = new ScrollView(this);
        scroll.setFocusable(true);
        text = new TextView(this);
        text.setTextColor(Color.LTGRAY);
        text.setTextSize(15);
        text.setTypeface(Typeface.MONOSPACE);
        text.setTextIsSelectable(true);
        scroll.addView(text);
        root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        setContentView(root);
        grant.setOnClickListener(v -> load(true));
        refresh.setOnClickListener(v -> load(false));
        live.setOnClickListener(v -> {
            auto = !auto;
            live.setText(auto ? "Live: on" : "Live: off");
            ui.removeCallbacks(tick);
            if (auto) ui.post(tick);
        });
        share.setOnClickListener(v -> {
            Intent send = new Intent(Intent.ACTION_SEND);
            send.setType("text/plain");
            send.putExtra(Intent.EXTRA_TEXT, report);
            startActivity(Intent.createChooser(send,"Share diagnostics"));
        });
        showAccess(false, "checking");
        text.setText("Root access required. Approve the Magisk superuser request. If it does not appear, select Grant root access.");
        grant.requestFocus();
        // Request through Magisk itself after the activity is visible.
        ui.post(() -> load(true));
    }

    private void refreshTick() {
        if (auto && rootGranted && !isDestroyed()) {
            if (!busy) load(false);
            ui.postDelayed(tick, 5000);
        }
    }

    private void showAccess(boolean granted, String status) {
        rootGranted = granted;
        rootStatus.setText("Root access: " + status);
        rootStatus.setTextColor(granted ? Color.rgb(134,239,172) : Color.LTGRAY);
        grant.setVisibility(granted ? View.GONE : View.VISIBLE);
        grant.setEnabled(!busy);
        refresh.setEnabled(granted && !busy);
        live.setEnabled(granted && !busy);
        share.setEnabled(granted && !busy && !report.isEmpty());
        if (!granted) stopLive();
    }

    private void stopLive() {
        auto = false;
        live.setText("Live: off");
        ui.removeCallbacks(tick);
    }

    private void load(boolean requestRoot) {
        if (busy || isDestroyed() || (!requestRoot && !rootGranted)) return;
        busy = true;
        grant.setEnabled(false);
        refresh.setEnabled(false);
        live.setEnabled(false);
        share.setEnabled(false);
        if (requestRoot) {
            rootStatus.setText("Root access: requesting");
            text.setText("Approve the Magisk superuser prompt. If access was previously denied, change the app's policy in Magisk > Superuser, then retry.");
        }
        worker.execute(() -> {
            String result;
            boolean granted = false;
            String status = "unavailable";
            boolean readable = false;
            Process process = null;
            try {
                // Fixed read-only commands. Magisk owns the authorization decision.
                String command = "test $(id -u) = 0 || exit 77; echo ROOT_GRANTED; "
                    + "test -r /data/adb/modules/onn_hdr10_autofix/module.prop || exit 78; "
                    + "test -r /data/adb/onn_hdr10_autofix/monitor.log || exit 79; "
                    + "cat /data/adb/modules/onn_hdr10_autofix/module.prop; echo; echo HDMI output:; "
                    + "cat /sys/class/amhdmitx/amhdmitx0/hdmi_hdr_status; echo; echo Source:; "
                    + "cat /sys/class/amdolby_vision/src_format; echo; echo Successful recoveries in current log:; "
                    + "grep -F '[OK]' /data/adb/onn_hdr10_autofix/monitor.log | grep -c 'HDMI output:'; "
                    + "echo; tail -150 /data/adb/onn_hdr10_autofix/monitor.log";
                process = new ProcessBuilder("su","-c",command).redirectErrorStream(true).start();
                activeProcess = process;
                final Process child = process;
                java.util.concurrent.Future<String> output = reader.submit(() -> {
                    ByteArrayOutputStream buf = new ByteArrayOutputStream();
                    try (InputStream in = child.getInputStream()) {
                        byte[] block = new byte[4096];
                        int n;
                        while ((n=in.read(block)) != -1) {
                            int room = 131072 - buf.size();
                            if (room > 0) buf.write(block,0,Math.min(n,room));
                        }
                    }
                    return buf.toString("UTF-8").replace("\r","");
                });
                if (!process.waitFor(90, TimeUnit.SECONDS)) {
                    process.destroyForcibly();
                    output.cancel(true);
                    throw new IOException("Magisk request timed out. Retry or check Superuser settings.");
                }
                int code = process.exitValue();
                String value = output.get(5, TimeUnit.SECONDS);
                granted = value.startsWith("ROOT_GRANTED\n");
                status = granted ? "Granted" : "not granted";
                readable = granted && code == 0;
                if (readable) {
                    result = value.substring("ROOT_GRANTED\n".length());
                } else if (granted) {
                    result = "Root granted, but module diagnostics are unavailable (exit " + code + "). Check that the module is enabled and has completed startup, then refresh.";
                } else {
                    result = "Root access was not granted. Select Grant root access to retry. If Magisk has remembered a denial, enable HDR10 AutoFix in Magisk > Superuser.";
                }
            } catch (Exception e) {
                result = "Unable to read diagnostics: " + e.getMessage() + "\nCheck Magisk and select Grant root access to retry.";
            } finally {
                if (process != null) process.destroy();
                activeProcess = null;
            }
            final String value = result, access = status;
            final boolean allowed = granted, ok = readable;
            ui.post(() -> {
                if (isDestroyed()) return;
                busy = false;
                report = ok ? value : "";
                text.setText(value);
                showAccess(allowed, access);
                if (!allowed) grant.requestFocus();
                else if (requestRoot) refresh.requestFocus();
                if (!ok) stopLive();
            });
        });
    }

    @Override protected void onStop() {
        stopLive();
        super.onStop();
    }
    @Override protected void onDestroy() {
        ui.removeCallbacks(tick);
        Process p = activeProcess;
        if (p != null) p.destroyForcibly();
        worker.shutdownNow();
        reader.shutdownNow();
        super.onDestroy();
    }
}
