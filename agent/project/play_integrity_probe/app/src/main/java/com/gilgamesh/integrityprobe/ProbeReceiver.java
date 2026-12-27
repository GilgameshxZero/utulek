package com.gilgamesh.integrityprobe;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;

import com.google.android.play.core.integrity.IntegrityManager;
import com.google.android.play.core.integrity.IntegrityManagerFactory;
import com.google.android.play.core.integrity.IntegrityTokenRequest;
import com.google.android.play.core.integrity.IntegrityTokenResponse;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

public class ProbeReceiver extends BroadcastReceiver {
    private static final String API_URL = "https://integrity.1nikolas.dev/api/check?token=";

    public static final String ACTION_RUN = "com.gilgamesh.integrityprobe.RUN";
    public static final String ACTION_VALIDATE_KEYBOX = "com.gilgamesh.integrityprobe.VALIDATE_KEYBOX";
    public static final String ACTION_NOTIFY = "com.gilgamesh.integrityprobe.NOTIFY";
    public static final String ACTION_CANCEL_NOTIFY = "com.gilgamesh.integrityprobe.CANCEL_NOTIFY";
    private static final String CHANNEL_ID = "integrity_autorefresh";
    private static final int NOTIFICATION_ID = 1001;

    @Override
    public void onReceive(Context context, Intent intent) {
        final String action = intent != null ? intent.getAction() : null;
        final PendingResult pending = goAsync();
        final Context app = context.getApplicationContext();
        new Thread(() -> {
            try {
                if (ACTION_VALIDATE_KEYBOX.equals(action)) {
                    File candidate = new File(app.getFilesDir(), "keybox_candidate.xml");
                    writeFile(app, "validate.json", KeyboxValidator.validate(candidate));
                } else if (ACTION_NOTIFY.equals(action)) {
                    String title = intent.getStringExtra("title");
                    String text = intent.getStringExtra("text");
                    postNotification(app, title != null ? title : "Integrity auto-refresh failed",
                            text != null ? text : "Unknown error");
                } else if (ACTION_CANCEL_NOTIFY.equals(action)) {
                    NotificationManager nm = (NotificationManager) app.getSystemService(Context.NOTIFICATION_SERVICE);
                    if (nm != null) nm.cancel(NOTIFICATION_ID);
                } else {
                    runProbe(app);
                }
            } catch (Throwable t) {
                String err = "{\"error\":" + quote(String.valueOf(t)) + "}";
                if (ACTION_VALIDATE_KEYBOX.equals(action)) writeFile(app, "validate.json", err);
                else writeFile(app, "verdict.json", err);
            } finally {
                pending.finish();
            }
        }, "integrity-probe").start();
    }

    private static void runProbe(Context ctx) throws Exception {
        String nonce = UUID.randomUUID().toString();
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<String> tokenRef = new AtomicReference<>();
        AtomicReference<Throwable> errRef = new AtomicReference<>();

        IntegrityManager manager = IntegrityManagerFactory.create(ctx);
        manager.requestIntegrityToken(
                IntegrityTokenRequest.builder().setNonce(nonce).build()
        ).addOnSuccessListener((IntegrityTokenResponse response) -> {
            tokenRef.set(response.token());
            latch.countDown();
        }).addOnFailureListener((Exception e) -> {
            errRef.set(e);
            latch.countDown();
        });

        if (!latch.await(40, TimeUnit.SECONDS)) {
            writeResult(ctx, "{\"error\":\"timeout requesting token\"}");
            return;
        }
        if (errRef.get() != null) {
            Throwable e = errRef.get();
            writeResult(ctx, "{\"error\":" + quote(e.getClass().getSimpleName() + ": " + e.getMessage()) + "}");
            return;
        }

        String token = tokenRef.get();
        HttpURLConnection conn = (HttpURLConnection) new URL(API_URL + URLEncoder.encode(token, "UTF-8")).openConnection();
        conn.setConnectTimeout(20000);
        conn.setReadTimeout(30000);
        conn.setRequestMethod("GET");
        int code = conn.getResponseCode();
        InputStream is = code >= 400 ? conn.getErrorStream() : conn.getInputStream();
        StringBuilder body = new StringBuilder();
        if (is != null) {
            try (BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null) body.append(line);
            }
        }
        conn.disconnect();
        if (code < 200 || code >= 300) {
            writeResult(ctx, "{\"error\":\"server HTTP " + code + "\",\"body\":" + quote(body.toString()) + "}");
        } else {
            writeResult(ctx, body.toString());
        }
    }

    private static void postNotification(Context ctx, String title, String text) {
        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID, "Integrity auto-refresh", NotificationManager.IMPORTANCE_DEFAULT);
        channel.setDescription("Alerts when Play Integrity keybox/fingerprint auto-refresh fails");
        nm.createNotificationChannel(channel);
        Notification notification = new Notification.Builder(ctx, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.stat_notify_error)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setAutoCancel(true)
                .setCategory(Notification.CATEGORY_ERROR)
                .build();
        nm.notify(NOTIFICATION_ID, notification);
    }

    private static String quote(String s) {
        StringBuilder sb = new StringBuilder("\"");
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '\\': sb.append("\\\\"); break;
                case '"': sb.append("\\\""); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                default:
                    if (c < 0x20) sb.append(String.format("\\u%04x", (int) c));
                    else sb.append(c);
            }
        }
        return sb.append('"').toString();
    }

    private static void writeResult(Context ctx, String json) {
        writeFile(ctx, "verdict.json", json);
    }

    private static void writeFile(Context ctx, String name, String json) {
        try {
            File out = new File(ctx.getFilesDir(), name);
            try (FileOutputStream fos = new FileOutputStream(out)) {
                fos.write(json.getBytes(StandardCharsets.UTF_8));
                fos.getFD().sync();
            }
        } catch (Throwable ignored) {
        }
    }
}
