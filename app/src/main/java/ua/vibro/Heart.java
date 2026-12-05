package ua.vibro;

import android.content.Context;
import android.media.AudioAttributes;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;

// Ритм: пауза, вібрація, пауза, вібрація... у мілісекундах
class Heart {
    static final String DEFAULT = "0, 120, 120, 160, 600, 120, 120, 160, 600, 120, 120, 160, 600, 120, 120, 160";

    // null, якщо рядок введено неправильно
    static long[] parse(String text) {
        String[] parts = text.trim().split("[,\\s]+");
        if (parts.length < 2 || parts.length > 64) return null;
        long[] pattern = new long[parts.length];
        for (int i = 0; i < parts.length; i++) {
            if (!parts[i].matches("[0-9]{1,4}")) return null;
            pattern[i] = Long.parseLong(parts[i]);
            if (pattern[i] > 5000) return null;
        }
        return pattern;
    }

    @SuppressWarnings("deprecation")
    static void vibrate(Context context) {
        long[] pattern = parse(context.getSharedPreferences("vibro", Context.MODE_PRIVATE)
                .getString("rhythm", DEFAULT));
        if (pattern == null) pattern = parse(DEFAULT);
        Vibrator v = (Vibrator) context.getSystemService(Context.VIBRATOR_SERVICE);
        if (Build.VERSION.SDK_INT >= 21) {
            AudioAttributes a = new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build();
            if (Build.VERSION.SDK_INT >= 26) v.vibrate(VibrationEffect.createWaveform(pattern, -1), a);
            else v.vibrate(pattern, -1, a);
        } else v.vibrate(pattern, -1);
    }
}
