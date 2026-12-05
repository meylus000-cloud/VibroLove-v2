package ua.vibro;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Bundle;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.view.Gravity;
import android.widget.*;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.util.UUID;

public class MainActivity extends Activity {
    private EditText code;
    private TextView status;
    private SharedPreferences prefs;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences("vibro", MODE_PRIVATE);
        if (!prefs.contains("id")) prefs.edit().putString("id", UUID.randomUUID().toString()).apply();

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setPadding(48, 48, 48, 48);
        root.setBackgroundColor(Color.rgb(43, 16, 32));

        TextView title = new TextView(this);
        title.setText("VibroLove \u2665");
        title.setTextSize(34);
        title.setTextColor(Color.rgb(255, 128, 171));
        title.setGravity(Gravity.CENTER);

        code = new EditText(this);
        code.setHint("Спільний код (від 8 символів, латиниця та цифри)");
        code.setSingleLine();
        code.setText(prefs.getString("code", ""));
        code.setTextColor(Color.WHITE);
        code.setHintTextColor(Color.rgb(190, 150, 170));
        code.setGravity(Gravity.CENTER);
        status = new TextView(this);
        status.setTextColor(Color.WHITE);
        status.setGravity(Gravity.CENTER);

        Button connect = new Button(this);
        connect.setText("Підключитися");
        connect.setOnClickListener(v -> {
            if (!saveCode()) return;
            Intent i = new Intent(this, ListenService.class);
            stopService(i);
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(i); else startService(i);
            status.setText("Приймання увімкнено. Стан з'єднання дивіться у сповіщенні.");
        });

        Button send = new Button(this);
        send.setText("\u2665");
        send.setContentDescription("Вібрувати");
        send.setTextSize(80);
        send.setTextColor(Color.WHITE);
        StateListDrawable round = new StateListDrawable();
        round.addState(new int[]{android.R.attr.state_pressed}, shape(Color.rgb(150, 0, 20), 1000));
        round.addState(new int[]{}, shape(Color.rgb(229, 20, 45), 1000));
        send.setBackgroundDrawable(round);
        send.setOnClickListener(v -> { if (saveCode()) send(); });

        Button stop = new Button(this);
        stop.setText("Вимкнути");
        stop.setOnClickListener(v -> {
            stopService(new Intent(this, ListenService.class));
            status.setText("Приймання вимкнено");
        });

        connect.setBackgroundDrawable(shape(Color.rgb(233, 30, 99), 100));
        connect.setTextColor(Color.WHITE);
        stop.setBackgroundDrawable(shape(Color.rgb(85, 45, 65), 100));
        stop.setTextColor(Color.WHITE);

        int size = Math.round(220 * getResources().getDisplayMetrics().density);
        LinearLayout.LayoutParams circle = new LinearLayout.LayoutParams(size, size);
        circle.setMargins(0, 48, 0, 48);

        root.addView(title, -1, -2);
        root.addView(code, -1, -2);
        root.addView(connect, -1, -2);
        root.addView(send, circle);
        root.addView(stop, -1, -2);
        root.addView(status, -1, -2);

        TextView label = new TextView(this);
        label.setText("Ритм серцебиття на цьому пристрої, мс\n(пауза, вібрація, пауза, вібрація...)");
        label.setTextColor(Color.rgb(255, 128, 171));
        label.setGravity(Gravity.CENTER);
        label.setPadding(0, 48, 0, 8);

        EditText rhythm = new EditText(this);
        rhythm.setTextColor(Color.WHITE);
        rhythm.setText(prefs.getString("rhythm", Heart.DEFAULT));

        Button save = new Button(this);
        save.setText("Зберегти й перевірити");
        save.setTextColor(Color.WHITE);
        save.setBackgroundDrawable(shape(Color.rgb(233, 30, 99), 100));
        save.setOnClickListener(v -> {
            String text = rhythm.getText().toString().trim();
            if (Heart.parse(text) == null) {
                status.setText("Введіть від 2 до 64 чисел (0-5000) через кому");
                return;
            }
            prefs.edit().putString("rhythm", text).apply();
            status.setText("Ритм збережено");
            Heart.vibrate(this);
        });

        Button reset = new Button(this);
        reset.setText("Стандартне серцебиття");
        reset.setTextColor(Color.WHITE);
        reset.setBackgroundDrawable(shape(Color.rgb(85, 45, 65), 100));
        reset.setOnClickListener(v -> {
            rhythm.setText(Heart.DEFAULT);
            prefs.edit().remove("rhythm").apply();
            status.setText("Повернуто стандартний ритм");
        });

        root.addView(label, -1, -2);
        root.addView(rhythm, -1, -2);
        root.addView(save, -1, -2);
        root.addView(reset, -1, -2);
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(Color.rgb(43, 16, 32));
        scroll.addView(root);
        setContentView(scroll);

        if (Build.VERSION.SDK_INT >= 33)
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
    }

    private GradientDrawable shape(int color, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(radius);
        return d;
    }

    private boolean saveCode() {
        String c = code.getText().toString().trim();
        if (!c.matches("[A-Za-z0-9_-]{8,50}")) {
            status.setText("Код: 8-50 латинських літер або цифр");
            return false;
        }
        prefs.edit().putString("code", c).apply();
        return true;
    }

    private void send() {
        String url = "https://ntfy.sh/vibro-" + prefs.getString("code", "");
        String id = prefs.getString("id", "");
        status.setText("Надсилаю...");
        new Thread(() -> {
            String result;
            try {
                HttpURLConnection c = Net.open(this, url);
                c.setConnectTimeout(10000);
                c.setReadTimeout(10000);
                c.setRequestMethod("POST");
                c.setRequestProperty("Cache", "no");
                c.setDoOutput(true);
                try (OutputStream o = c.getOutputStream()) { o.write(("v:" + id).getBytes("UTF-8")); }
                int r = c.getResponseCode();
                result = r == 200 ? "Надіслано на сервер" : "Помилка сервера: " + r;
                c.disconnect();
            } catch (Exception e) {
                result = "Немає з'єднання";
            }
            String text = result;
            runOnUiThread(() -> status.setText(text));
        }).start();
    }
}
