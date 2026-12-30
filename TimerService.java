package com.tag.timer;

import android.app.*;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.IntentFilter;
import android.view.View;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.content.res.Configuration;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.widget.LinearLayout;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioPlaybackCaptureConfiguration;
import android.media.AudioRecord;
import android.media.Image;
import android.media.ImageReader;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.*;
import android.util.DisplayMetrics;
import android.view.*;
import android.widget.TextView;
import java.nio.ByteBuffer;
import java.util.ArrayDeque;
import java.util.Locale;

public class TimerService extends Service {
    // Lower TINT and JUMP if flashes are missed, raise them if there are false ones
    static final int TINT = 30, JUMP = 25;
    static final long COOLDOWN = 1200;

    // Sound match needed, 0 to 1. Lower it if real tags are missed.
    static final double MATCH = 0.6;
    static final long PAIR = 700;       // flash and sound must be this close (ms)
    static final int N = 512, HOP = 256, FRAMES = 18, BANDS = 20;
    static final int[] EDGES = {4, 5, 6, 7, 9, 11, 14, 17, 21, 26, 32, 39, 49, 60, 74, 91, 111, 137, 169, 208, 256};
    // Fingerprint of the tag sound
    static final String[] SOUND = {
            "-0.0012 0.0364 0.0425 0.0351 0.0044 -0.0214 -0.0210 -0.0108 -0.0675 -0.0808 -0.0900 -0.0587 -0.0259 -0.0510 -0.0802 -0.0455 -0.0424 -0.0605 -0.0594 -0.0690",
            "0.0578 0.0988 0.1064 0.0873 0.0510 0.0096 0.0197 0.0357 -0.0262 -0.0328 -0.0511 -0.0120 0.0182 -0.0087 -0.0250 0.0027 -0.0009 -0.0174 -0.0121 -0.0301",
            "0.0427 0.1131 0.1103 0.0689 0.0283 -0.0063 0.0268 0.0354 -0.0462 -0.0246 -0.0575 -0.0114 0.0134 -0.0171 -0.0078 -0.0018 -0.0006 -0.0123 -0.0015 -0.0179",
            "0.0714 0.1176 0.1050 0.0324 -0.0068 -0.0054 0.0258 0.0179 -0.0491 -0.0143 -0.0567 0.0075 0.0171 -0.0020 -0.0177 0.0088 0.0102 -0.0013 0.0047 0.0072",
            "0.0769 0.1150 0.1042 0.0621 0.0444 0.0509 0.0170 0.0471 0.0403 0.0089 0.0181 0.0306 0.0365 0.0246 0.0416 0.0238 0.0298 0.0264 0.0371 0.0193",
            "0.0333 0.0846 0.0829 0.0888 0.0946 0.1004 0.0329 -0.0035 0.0130 0.0394 0.0153 0.0162 0.0384 0.0152 0.0157 0.0170 0.0257 0.0283 0.0385 0.0210",
            "0.0273 0.0403 0.0384 0.0958 0.0830 0.0721 0.0397 0.0634 0.0481 0.0449 0.0475 0.0365 0.0518 0.0301 0.0438 0.0338 0.0504 0.0375 0.0393 0.0221",
            "0.0115 0.0140 0.0585 0.0601 0.0634 0.0799 0.0507 0.0325 0.0383 0.0151 0.0187 0.0011 0.0489 0.0148 0.0277 0.0213 0.0225 0.0321 0.0217 0.0133",
            "-0.0539 -0.0206 0.0357 0.0832 0.0690 0.0706 0.0143 0.0452 0.0580 0.0364 0.0749 0.0222 0.0282 0.0453 0.0152 0.0211 0.0329 0.0306 0.0245 0.0165",
            "0.0028 -0.0568 0.0141 0.0303 0.0211 0.0383 0.0342 0.0456 0.0700 -0.0133 -0.0066 0.0055 0.0042 0.0362 0.0054 -0.0069 0.0361 0.0364 0.0135 0.0191",
            "-0.0607 -0.0313 0.0030 0.0096 0.0358 0.0295 -0.0127 0.0109 0.0776 -0.0012 -0.0011 0.0466 -0.0038 0.0550 0.0007 0.0040 0.0444 0.0452 0.0138 0.0163",
            "-0.0393 -0.0227 -0.0103 -0.0208 -0.0141 -0.0106 -0.0043 -0.0067 0.0608 -0.0058 -0.0081 0.0768 0.0254 0.0486 -0.0018 0.0046 0.0502 0.0402 0.0253 0.0236",
            "-0.1085 -0.0664 -0.0419 -0.0215 -0.0295 -0.0704 -0.0665 -0.0105 0.0310 -0.0242 -0.0072 0.1062 0.0147 0.0113 -0.0225 -0.0031 0.0445 0.0530 0.0057 0.0407",
            "-0.0905 -0.0702 -0.0814 -0.0404 -0.0430 -0.0769 -0.0852 -0.0238 -0.0259 -0.0510 -0.0214 0.1070 0.0294 0.0034 -0.0213 -0.0083 0.0620 0.0548 0.0190 0.0391",
            "-0.1118 -0.0571 -0.0470 -0.0596 -0.0385 -0.0985 -0.0795 -0.0369 -0.0482 -0.0611 -0.0468 0.0850 0.0250 -0.0085 -0.0318 -0.0255 0.0521 0.0436 0.0154 0.0260",
            "-0.0780 -0.0577 -0.0479 -0.0792 -0.1074 -0.1008 -0.0773 -0.0566 -0.0689 -0.0751 -0.0590 0.0663 0.0200 -0.0320 -0.0570 -0.0334 0.0279 0.0121 0.0031 -0.0055",
            "-0.1188 -0.0977 -0.0849 -0.0852 -0.0812 -0.1241 -0.0919 -0.0825 -0.1040 -0.1114 -0.0771 -0.0027 0.0092 -0.0683 -0.0692 -0.0538 -0.0062 -0.0124 -0.0086 -0.0470",
            "-0.1066 -0.0855 -0.1087 -0.1057 -0.1154 -0.1089 -0.1035 -0.0980 -0.1226 -0.1155 -0.1214 -0.0151 -0.0579 -0.0710 -0.0970 -0.0825 -0.0181 -0.0732 -0.0235 -0.0776"};

    private volatile long lastSound = -10000;
    private volatile double bestScore;
    private volatile long bestAt;
    private volatile boolean heard;
    private volatile Thread listener;
    private final long[] flashAt = {-10000, -10000};

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ArrayDeque<int[][]> history = new ArrayDeque<>();
    private MediaProjection projection;
    private VirtualDisplay display;
    private ImageReader reader;
    private LinearLayout overlay;
    private TextView youView, themView, sessionView, button, scoreView;
    private boolean running, paused;
    private TextView pauseButton;
    private long session;
    private int[][] latest;
    private int state = -1;              // 0 = you are runner, 1 = they are
    private final long[] total = new long[2];
    private long lastTick, lastFlash;

    @Override public IBinder onBind(Intent i) { return null; }

    @Override
    public int onStartCommand(Intent intent, int flags, int id) {
        if (intent == null || projection != null) return START_NOT_STICKY;
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("t", "Tag Timer", NotificationManager.IMPORTANCE_LOW));
        Notification n = new Notification.Builder(this, "t")
                .setContentTitle("Tag Timer is running")
                .setSmallIcon(android.R.drawable.ic_media_play).build();
        if (Build.VERSION.SDK_INT >= 29)
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);
        else startForeground(1, n);

        projection = getSystemService(MediaProjectionManager.class)
                .getMediaProjection(intent.getIntExtra("code", 0), intent.getParcelableExtra("data"));
        projection.registerCallback(new MediaProjection.Callback() {
            @Override public void onStop() {   // e.g. the screen locked
                if (projection == null) return;
                pause();
                releaseCapture();
            }
        }, handler);
        setupCapture();
        startListening();
        if (overlay == null) {
            showOverlay();
            registerReceiver(screenOff, new IntentFilter(Intent.ACTION_SCREEN_OFF));
            lastTick = SystemClock.elapsedRealtime();
            handler.post(tick);
        } else if (running) {       // capture allowed again after RESUME
            flashAt[0] = flashAt[1] = -10000;
            paused = false;
            refresh();
        } else {
            start();
        }
        return START_NOT_STICKY;
    }

    private void setupCapture() {
        DisplayMetrics m = new DisplayMetrics();
        getSystemService(DisplayManager.class).getDisplay(Display.DEFAULT_DISPLAY).getRealMetrics(m);
        int w = m.widthPixels / 4, h = m.heightPixels / 4;
        ImageReader old = reader;
        reader = ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 2);
        if (display == null) {
            display = projection.createVirtualDisplay("tag", w, h, m.densityDpi,
                    DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, reader.getSurface(), null, handler);
        } else {
            display.resize(w, h, m.densityDpi);
            display.setSurface(reader.getSurface());
        }
        if (old != null) old.close();
        latest = null;
        history.clear();
    }

    @Override
    public void onConfigurationChanged(Configuration c) {  // screen rotated
        super.onConfigurationChanged(c);
        if (projection != null) setupCapture();
    }

    private void startListening() {
        if (Build.VERSION.SDK_INT < 29) return;
        AudioPlaybackCaptureConfiguration config = new AudioPlaybackCaptureConfiguration.Builder(projection)
                .addMatchingUsage(AudioAttributes.USAGE_GAME)
                .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
                .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN).build();
        AudioRecord record = new AudioRecord.Builder()
                .setAudioPlaybackCaptureConfig(config)
                .setAudioFormat(new AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(16000)
                        .setChannelMask(AudioFormat.CHANNEL_IN_MONO).build())
                .setBufferSizeInBytes(16000).build();
        listener = new Thread(() -> listen(record));
        listener.start();
    }

    private void listen(AudioRecord record) {
        double[][] want = new double[FRAMES][BANDS];
        for (int t = 0; t < FRAMES; t++) {
            String[] v = SOUND[t].split(" ");
            for (int b = 0; b < BANDS; b++) want[t][b] = Double.parseDouble(v[b]);
        }
        short[] chunk = new short[HOP];
        double[] window = new double[N], re = new double[N], im = new double[N];
        double[][] ring = new double[FRAMES][BANDS];
        int count = 0;
        record.startRecording();
        while (listener == Thread.currentThread()) {
            if (record.read(chunk, 0, HOP) != HOP) break;
            System.arraycopy(window, HOP, window, 0, N - HOP);
            for (int i = 0; i < HOP; i++) {
                window[N - HOP + i] = chunk[i] / 32768.0;
                if (chunk[i] != 0) heard = true;
            }
            for (int i = 0; i < N; i++) {
                re[i] = window[i] * (0.5 - 0.5 * Math.cos(2 * Math.PI * i / N));
                im[i] = 0;
            }
            fft(re, im);
            double[] row = ring[count % FRAMES];
            for (int b = 0; b < BANDS; b++) {
                double sum = 1e-2;
                for (int k = EDGES[b]; k < EDGES[b + 1]; k++) sum += re[k] * re[k] + im[k] * im[k];
                row[b] = Math.log10(sum);
            }
            if (++count < FRAMES) continue;
            double mean = 0, dot = 0, power = 0;
            for (double[] r : ring) for (double v : r) mean += v;
            mean /= FRAMES * BANDS;
            for (int t = 0; t < FRAMES; t++) for (int b = 0; b < BANDS; b++) {
                double v = ring[(count + t) % FRAMES][b] - mean;
                dot += v * want[t][b];
                power += v * v;
            }
            double score = dot / (Math.sqrt(power) + 1e-9);
            long now = SystemClock.elapsedRealtime();
            if (score > 0.35 && (score > bestScore || now - bestAt > 1000)) {
                bestScore = score;
                bestAt = now;
            }
            if (score > MATCH) lastSound = now;
        }
        record.release();
    }

    private static void fft(double[] re, double[] im) {
        int n = re.length;
        for (int i = 1, j = 0; i < n; i++) {
            int bit = n >> 1;
            for (; (j & bit) != 0; bit >>= 1) j ^= bit;
            j ^= bit;
            if (i < j) {
                double a = re[i]; re[i] = re[j]; re[j] = a;
                a = im[i]; im[i] = im[j]; im[j] = a;
            }
        }
        for (int len = 2; len <= n; len <<= 1) {
            double angle = -2 * Math.PI / len;
            for (int i = 0; i < n; i += len) {
                for (int k = 0; k < len / 2; k++) {
                    double c = Math.cos(angle * k), s = Math.sin(angle * k);
                    int a = i + k, b = a + len / 2;
                    double x = re[b] * c - im[b] * s, y = re[b] * s + im[b] * c;
                    re[b] = re[a] - x; im[b] = im[a] - y;
                    re[a] += x; im[a] += y;
                }
            }
        }
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private GradientDrawable rounded(int color) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(14));
        return d;
    }

    private TextView label(int size, int color) {
        TextView v = new TextView(this);
        v.setTextSize(size);
        v.setTextColor(color);
        v.setTypeface(Typeface.DEFAULT_BOLD);
        v.setGravity(Gravity.CENTER);
        v.setPadding(dp(10), dp(2), dp(10), dp(2));
        return v;
    }

    private WindowManager.LayoutParams params(int flags) {
        return new WindowManager.LayoutParams(-2, -2,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | flags, PixelFormat.TRANSLUCENT);
    }

    private void showOverlay() {
        overlay = new LinearLayout(this);
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackground(rounded(0xDD15151C));
        panel.setPadding(dp(6), dp(6), dp(6), dp(6));
        youView = label(16, Color.WHITE);
        themView = label(16, Color.WHITE);
        sessionView = label(12, 0xFFAAAAB5);
        panel.addView(youView, -1, -2);
        panel.addView(themView, -1, -2);
        panel.addView(sessionView, -1, -2);
        panel.setOnLongClickListener(v -> { stopSelf(); return true; });

        button = label(16, Color.WHITE);
        button.setMinWidth(dp(76));
        button.setOnClickListener(v -> {
            if (running) end();
            else if (projection == null) askCapture();
            else start();
        });
        overlay.addView(panel, -2, -2);
        LinearLayout.LayoutParams side = new LinearLayout.LayoutParams(-2, -1);
        side.leftMargin = dp(6);
        overlay.addView(button, side);
        pauseButton = label(14, Color.WHITE);
        pauseButton.setMinWidth(dp(84));
        pauseButton.setBackground(rounded(0xFF3A6FD8));
        pauseButton.setOnClickListener(v -> {
            if (!paused) pause();
            else if (projection == null) askCapture();
            else { paused = false; refresh(); }
        });
        LinearLayout.LayoutParams side2 = new LinearLayout.LayoutParams(-2, -1);
        side2.leftMargin = dp(6);
        overlay.addView(pauseButton, side2);

        WindowManager.LayoutParams p = params(0);
        p.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        p.y = dp(20);
        refresh();
        getSystemService(WindowManager.class).addView(overlay, p);
    }

    private void start() {
        hideScore();
        total[0] = total[1] = 0;
        session = 0;
        state = -1;
        flashAt[0] = flashAt[1] = -10000;
        lastSound = -10000;
        lastFlash = 0;
        lastTick = SystemClock.elapsedRealtime();
        running = true;
        paused = false;
        refresh();
    }

    private void end() {
        long now = SystemClock.elapsedRealtime();
        count(now);
        running = false;
        paused = false;
        refresh();
        showScore();
        saveMatch();
    }

    private void saveMatch() {
        if (session <= 0) return;
        android.content.SharedPreferences prefs = getSharedPreferences("tag", MODE_PRIVATE);
        try {
            org.json.JSONArray all = new org.json.JSONArray(prefs.getString("matches", "[]"));
            all.put(new org.json.JSONObject()
                    .put("mode", "classic")
                    .put("time", System.currentTimeMillis())
                    .put("you", Math.round(total[0] * 100.0 / session))
                    .put("them", Math.round(total[1] * 100.0 / session))
                    .put("youMs", total[0])
                    .put("themMs", total[1]));
            prefs.edit().putString("matches", all.toString()).apply();
        } catch (org.json.JSONException ignored) { }
    }

    // adds the time since the last call, unless stopped or paused
    private void count(long now) {
        if (running && !paused) {
            session += now - lastTick;
            if (state >= 0) total[state] += now - lastTick;
        }
        lastTick = now;
    }

    private void pause() {
        if (!running || paused) return;
        count(SystemClock.elapsedRealtime());
        paused = true;
        refresh();
    }

    private final BroadcastReceiver screenOff = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) { pause(); }
    };

    private void askCapture() {
        startActivity(new Intent(this, MainActivity.class).putExtra("resume", true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
    }

    private void releaseCapture() {
        MediaProjection old = projection;
        projection = null;
        listener = null;
        if (display != null) display.release();
        display = null;
        if (reader != null) reader.close();
        reader = null;
        latest = null;
        history.clear();
        if (old != null) old.stop();
    }

    private final Runnable removeScore = this::hideScore;

    private void showScore() {
        if (session <= 0) return;
        scoreView = label(64, Color.RED);
        scoreView.setText(Math.round(total[0] * 100.0 / session) + " - "
                + Math.round(total[1] * 100.0 / session));
        scoreView.setShadowLayer(dp(6), 0, 0, Color.BLACK);
        WindowManager.LayoutParams p = params(WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE);
        p.gravity = Gravity.CENTER;
        p.alpha = 0.8f;    // lets touches pass through to the game
        getSystemService(WindowManager.class).addView(scoreView, p);
        handler.postDelayed(removeScore, 5000);
    }

    private void hideScore() {
        handler.removeCallbacks(removeScore);
        if (scoreView != null) getSystemService(WindowManager.class).removeView(scoreView);
        scoreView = null;
    }

    private void row(TextView v, String text, boolean active) {
        v.setText(text);
        v.setTextColor(active ? Color.BLACK : Color.WHITE);
        v.setBackground(active ? rounded(0xFFFFD60A) : null);
    }

    private void refresh() {
        row(youView, "You  " + fmt(total[0]), running && !paused && state == 0);
        row(themView, "Them  " + fmt(total[1]), running && !paused && state == 1);
        sessionView.setText("Session  " + fmt(session));
        pauseButton.setVisibility(running ? View.VISIBLE : View.GONE);
        pauseButton.setText(paused ? "RESUME" : "PAUSE");
        String want = running ? "END" : "START";
        if (!want.contentEquals(button.getText())) {
            button.setText(want);
            button.setBackground(rounded(running ? 0xFFD93636 : 0xFF23A455));
        }
    }

    private int[][] corners(Image img) {
        Image.Plane plane = img.getPlanes()[0];
        ByteBuffer buf = plane.getBuffer();
        int row = plane.getRowStride(), px = plane.getPixelStride(), size = 4, inset = 2;
        int[] xs = {inset, img.getWidth() - inset - size};
        int[] ys = {inset, img.getHeight() - inset - size};
        int[][] out = new int[4][3];
        int i = 0;
        for (int y0 : ys) for (int x0 : xs) {
            for (int y = y0; y < y0 + size; y++) for (int x = x0; x < x0 + size; x++)
                for (int c = 0; c < 3; c++) out[i][c] += buf.get(y * row + x * px + c) & 0xFF;
            for (int c = 0; c < 3; c++) out[i][c] /= size * size;
            i++;
        }
        return out;
    }

    private int detect(int[][] now, int[][] old) {
        for (int s = 0; s < 2; s++) {
            int main = s == 0 ? 2 : 0, other = 2 - main, sign = s == 0 ? -1 : 1;
            int tinted = 0, jumped = 0;
            for (int i = 0; i < 4; i++) {
                if (now[i][main] - Math.max(now[i][1], now[i][other]) > TINT) tinted++;
                if (sign * ((now[i][0] - now[i][2]) - (old[i][0] - old[i][2])) > JUMP) jumped++;
            }
            if (tinted >= 3 && jumped >= 2) return s;
        }
        return -1;
    }

    private String fmt(long ms) {
        return String.format(Locale.US, "%d:%04.1f", ms / 60000, (ms % 60000) / 1000.0);
    }

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            long now = SystemClock.elapsedRealtime();
            count(now);
            try (Image img = reader == null ? null : reader.acquireLatestImage()) {
                if (img != null) latest = corners(img);
            }
            if (latest != null) {
                if (!history.isEmpty() && now - lastFlash > COOLDOWN) {
                    int found = detect(latest, history.peekFirst());
                    if (found >= 0) flashAt[found] = now;
                }
                history.addLast(latest);
                if (history.size() > 8) history.removeFirst();
            }
            // switch only when a flash and the tag sound happen together
            long heardAt = lastSound;
            for (int s = 0; s < 2; s++) {
                if (running && s != state && now - lastFlash > COOLDOWN && now - flashAt[s] < PAIR
                        && Math.abs(flashAt[s] - heardAt) < PAIR) {
                    state = s;
                    lastFlash = now;
                }
            }
            refresh();
            handler.postDelayed(this, 33);
        }
    };

    @Override
    public void onDestroy() {
        handler.removeCallbacks(tick);
        hideScore();
        if (overlay != null) {
            unregisterReceiver(screenOff);
            getSystemService(WindowManager.class).removeView(overlay);
        }
        releaseCapture();
        super.onDestroy();
    }
}
