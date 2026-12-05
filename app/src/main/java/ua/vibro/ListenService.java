package ua.vibro;

import android.app.*;
import android.content.Intent;
import android.os.*;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import org.json.JSONObject;

public class ListenService extends Service {
    private volatile boolean running;
    private volatile HttpURLConnection connection;
    private PowerManager.WakeLock lock;

    @Override
    public IBinder onBind(Intent i) { return null; }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        Notification n = note("Підключаюся...");
        if (Build.VERSION.SDK_INT >= 34) startForeground(1, n, 512); // remoteMessaging
        else startForeground(1, n);
        if (!running) {
            running = true;
            lock = ((PowerManager) getSystemService(POWER_SERVICE))
                    .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "vibro:listen");
            lock.acquire();
            new Thread(this::listen).start();
        }
        return START_STICKY;
    }

    private Notification note(String text) {
        Notification.Builder b;
        if (Build.VERSION.SDK_INT >= 26) {
            getSystemService(NotificationManager.class).createNotificationChannel(
                    new NotificationChannel("v", "VibroLove", NotificationManager.IMPORTANCE_LOW));
            b = new Notification.Builder(this, "v");
        } else b = new Notification.Builder(this);
        b.setContentTitle("VibroLove").setContentText(text)
                .setSmallIcon(android.R.drawable.stat_notify_sync)
                .setContentIntent(PendingIntent.getActivity(this, 0,
                        new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE));
        return Build.VERSION.SDK_INT >= 16 ? b.build() : b.getNotification();
    }

    private void show(String text) {
        if (running) ((NotificationManager) getSystemService(NOTIFICATION_SERVICE)).notify(1, note(text));
    }

    private void listen() {
        String code = getSharedPreferences("vibro", MODE_PRIVATE).getString("code", "");
        String id = getSharedPreferences("vibro", MODE_PRIVATE).getString("id", "");
        while (running) {
            try {
                connection = Net.open(this, "https://ntfy.sh/vibro-" + code + "/json");
                connection.setConnectTimeout(10000);
                connection.setReadTimeout(90000);
                try (BufferedReader r = new BufferedReader(new InputStreamReader(connection.getInputStream(), "UTF-8"))) {
                    show("Підключено, чекаю на сигнал");
                    String line;
                    while (running && (line = r.readLine()) != null) {
                        JSONObject j = new JSONObject(line);
                        String m = j.optString("message");
                        if ("message".equals(j.optString("event")) && m.startsWith("v:") && !m.equals("v:" + id))
                            Heart.vibrate(this);
                    }
                }
            } catch (Exception ignored) { }
            show("Немає з'єднання, пробую знову...");
            SystemClock.sleep(5000);
        }
    }

    @Override
    public void onDestroy() {
        running = false;
        HttpURLConnection c = connection;
        if (c != null) new Thread(c::disconnect).start();
        if (lock != null && lock.isHeld()) lock.release();
        super.onDestroy();
    }
}
