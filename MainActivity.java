package com.tag.timer;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.projection.MediaProjectionManager;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class MainActivity extends Activity {
    private boolean inHistory;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        showHome();
        if (getIntent().getBooleanExtra("resume", false)) classic();
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private GradientDrawable rounded(int color) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(30));
        return d;
    }

    private Button pill(String text, int color) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(18);
        b.setTextColor(Color.WHITE);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setBackground(rounded(color));
        return b;
    }

    private void showHome() {
        inHistory = false;
        LinearLayout home = new LinearLayout(this);
        home.setGravity(Gravity.CENTER);
        home.setBackgroundColor(0xFF15151C);
        Button classic = pill("Classic", 0xFF2F6BE0);
        classic.setOnClickListener(v -> classic());
        Button history = pill("HISTORY", 0xFF23A455);
        history.setOnClickListener(v -> showHistory());
        LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(dp(150), dp(60));
        size.setMargins(dp(8), 0, dp(8), 0);
        home.addView(classic, size);
        home.addView(history, size);
        setContentView(home);
    }

    private void showHistory() {
        inHistory = true;
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(16), dp(40), dp(16), dp(40));
        Button back = pill("Back", 0xFF444452);
        back.setOnClickListener(v -> showHome());
        list.addView(back, dp(110), dp(48));

        JSONArray all = load();
        if (all.length() == 0) list.addView(card("No matches yet. Press END after a match to save it."));
        for (int i = all.length() - 1; i >= 0; i--) {     // newest first
            JSONObject m = all.optJSONObject(i);
            if (m == null) continue;
            final int index = i;
            String name = m.optString("name", "Opponent");
            long you = m.optLong("youMs"), them = m.optLong("themMs");
            String winner = you > them ? "You won" : them > you ? name + " won" : "Tie";
            String when = new SimpleDateFormat("MMM d, h:mm a", Locale.US).format(new Date(m.optLong("time")));
            TextView card = card("You vs " + name + "\n" + m.optInt("you") + " - " + m.optInt("them")
                    + "   " + winner + "\n" + when + "   (tap to name)");
            card.setOnClickListener(v -> rename(index));
            list.addView(card);
        }
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(0xFF15151C);
        scroll.addView(list);
        setContentView(scroll);
    }

    private TextView card(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(17);
        t.setTextColor(Color.WHITE);
        t.setPadding(dp(18), dp(14), dp(18), dp(14));
        GradientDrawable bg = rounded(0xFF252530);
        bg.setCornerRadius(dp(16));
        t.setBackground(bg);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(12);
        t.setLayoutParams(p);
        return t;
    }

    private JSONArray load() {
        try {
            return new JSONArray(getSharedPreferences("tag", MODE_PRIVATE).getString("matches", "[]"));
        } catch (JSONException e) {
            return new JSONArray();
        }
    }

    private void rename(int index) {
        EditText input = new EditText(this);
        input.setHint("Opponent's name");
        input.setSingleLine(true);
        new AlertDialog.Builder(this)
                .setTitle("Who did you play?")
                .setView(input)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save", (dialog, which) -> {
                    String name = input.getText().toString().trim();
                    if (name.isEmpty()) return;
                    JSONArray all = load();
                    try {
                        all.getJSONObject(index).put("name", name);
                    } catch (JSONException e) {
                        return;
                    }
                    SharedPreferences prefs = getSharedPreferences("tag", MODE_PRIVATE);
                    prefs.edit().putString("matches", all.toString()).apply();
                    showHistory();
                })
                .show();
    }

    @Override
    public void onBackPressed() {
        if (inHistory) showHome();
        else super.onBackPressed();
    }

    private void classic() {
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Allow display over other apps, then press Classic again", Toast.LENGTH_LONG).show();
            startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName())));
            return;
        }
        if (checkSelfPermission("android.permission.RECORD_AUDIO") != 0) {
            requestPermissions(new String[]{"android.permission.RECORD_AUDIO"}, 2);
            Toast.makeText(this, "Allow audio, then press Classic again", Toast.LENGTH_LONG).show();
            return;
        }
        MediaProjectionManager m = getSystemService(MediaProjectionManager.class);
        startActivityForResult(m.createScreenCaptureIntent(), 1);
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        if (request == 1 && result == RESULT_OK) {
            startForegroundService(new Intent(this, TimerService.class)
                    .putExtra("code", result).putExtra("data", data));
            moveTaskToBack(true);
        }
    }
}
