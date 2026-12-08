package com.mhtunnel.lite;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {

    private final int BG = Color.rgb(3, 6, 22);
    private final int PANEL = Color.rgb(12, 19, 43);
    private final int CYAN = Color.rgb(0, 220, 255);
    private final int BLUE = Color.rgb(0, 105, 255);
    private final int PURPLE = Color.rgb(145, 65, 255);
    private final int GOLD = Color.rgb(255, 195, 75);
    private final int WHITE = Color.WHITE;

    private TextView status, connect, slow, v2ray;
    private TextView statusSub;
    private TextView connectionTimeValue, pingValue, dataUsageValue;

    private String selected = "SlowDNS";
    private boolean demoConnected = false;
    private long sessionStartElapsed = 0L;

    private final Handler timerHandler =
            new Handler(Looper.getMainLooper());

    private final Runnable timerRunnable = new Runnable() {
        @Override
        public void run() {
            if (!demoConnected) return;

            updateSessionTimer();
            timerHandler.postDelayed(this, 1000);
        }
    };

    private int dp(float value) {
        return (int) (value *
                getResources().getDisplayMetrics().density + 0.5f);
    }

    private GradientDrawable shape(int color, int stroke, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radius));

        if (stroke != 0) {
            d.setStroke(dp(1), stroke);
        }
        return d;
    }

    private GradientDrawable gradient(int first, int second, int radius) {
        GradientDrawable d = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{first, second}
        );
        d.setCornerRadius(dp(radius));
        return d;
    }

    private GradientDrawable circleGradient(int first, int second) {
        GradientDrawable d = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{first, second}
        );
        d.setShape(GradientDrawable.OVAL);
        d.setStroke(dp(2), Color.rgb(80, 175, 255));
        return d;
    }

    private TextView label(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER);

        if (bold) {
            t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        }
        return t;
    }

    private LinearLayout vertical() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private LinearLayout horizontal() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    private void space(LinearLayout parent, int height) {
        View v = new View(this);
        parent.addView(v, new LinearLayout.LayoutParams(1, dp(height)));
    }

    private void padding(View view, int l, int t, int r, int b) {
        view.setPadding(dp(l), dp(t), dp(r), dp(b));
    }

    private LinearLayout.LayoutParams params(int width, int height) {
        return new LinearLayout.LayoutParams(
                width == -1 ? -1 : dp(width),
                height == -1 ? -1 : dp(height)
        );
    }

    private LinearLayout panel() {
        LinearLayout p = vertical();
        padding(p, 16, 15, 16, 15);
        p.setBackground(shape(PANEL, Color.rgb(35, 65, 115), 20));
        return p;
    }

    private void addSectionTitle(LinearLayout parent, String text) {
        TextView title = label(text, 11, CYAN, true);
        title.setGravity(Gravity.LEFT | Gravity.CENTER_VERTICAL);
        parent.addView(title);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);

        LinearLayout root = vertical();
        root.setBackground(gradient(
                BG, Color.rgb(17, 9, 48), 0
        ));

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);

        LinearLayout content = vertical();
        padding(content, 18, 14, 18, 20);

        // PREMIUM HEADER
        LinearLayout header = horizontal();

        TextView menu = label("⋮", 30, CYAN, true);
        header.addView(menu, params(42, 48));
        menu.setBackground(shape(PANEL,
                Color.rgb(35, 75, 135), 14));
        menu.setOnClickListener(v -> showProtocolMenu(menu));

        LinearLayout brand = vertical();

        TextView brandName = label(
                "MH TUNNEL LITE", 18, WHITE, true);
        brandName.setGravity(Gravity.LEFT | Gravity.CENTER_VERTICAL);

        TextView brandSub = label(
                "PREMIUM NETWORK EXPERIENCE", 8, CYAN, true);
        brandSub.setGravity(Gravity.LEFT | Gravity.CENTER_VERTICAL);

        brand.addView(brandName);
        brand.addView(brandSub);

        header.addView(brand,
                new LinearLayout.LayoutParams(0, -2, 1));

        TextView notification = label("♧", 24, GOLD, true);
        header.addView(notification, params(42, 48));

        content.addView(header);

        space(content, 22);

        // PREMIUM LOGO
        TextView logo = label("♛\nMH", 31, WHITE, true);
        logo.setBackground(gradient(PURPLE, BLUE, 30));
        logo.setElevation(dp(15));

        LinearLayout.LayoutParams logoParams = params(108, 108);
        logoParams.gravity = Gravity.CENTER;
        content.addView(logo, logoParams);

        space(content, 13);

        TextView title = label(
                "MH TUNNEL LITE", 23, WHITE, true);
        content.addView(title);

        TextView tagline = label(
                "FAST  •  PRIVATE  •  SECURE", 10, CYAN, true);
        content.addView(tagline);

        space(content, 10);

        TextView premium = label(
                "✦  PREMIUM EDITION  ✦", 9, GOLD, true);
        premium.setBackground(shape(
                Color.rgb(39, 28, 48),
                Color.rgb(120, 85, 45), 30));
        padding(premium, 15, 8, 15, 8);

        LinearLayout.LayoutParams premiumParams =
                new LinearLayout.LayoutParams(-2, -2);
        premiumParams.gravity = Gravity.CENTER;
        content.addView(premium, premiumParams);

        space(content, 25);

        // CONNECTION STATUS CARD
        LinearLayout statusCard = panel();

        LinearLayout statusRow = horizontal();

        TextView statusIcon = label(
                "●", 17, GOLD, true);
        statusRow.addView(statusIcon, params(30, 35));

        LinearLayout statusText = vertical();

        status = label(
                "DISCONNECTED", 13, WHITE, true);
        status.setGravity(Gravity.LEFT);

        statusSub = label(
                "Ready to connect", 10,
                Color.rgb(145, 165, 205), false);
        statusSub.setGravity(Gravity.LEFT);

        statusText.addView(status);
        statusText.addView(statusSub);

        statusRow.addView(statusText,
                new LinearLayout.LayoutParams(0, -2, 1));

        TextView ready = label(
                "VPN READY", 9, CYAN, true);
        ready.setBackground(shape(
                Color.rgb(8, 49, 73),
                Color.rgb(0, 140, 190), 20));
        padding(ready, 11, 7, 11, 7);
        statusRow.addView(ready);

        statusCard.addView(statusRow);
        content.addView(statusCard);

        space(content, 23);

        // PROTOCOL SELECTOR
        addSectionTitle(content, "SELECT PROTOCOL");
        space(content, 11);

        LinearLayout protocols = horizontal();

        slow = label("◈  SlowDNS", 13, WHITE, true);
        v2ray = label("◇  V2Ray", 13, WHITE, true);

        padding(slow, 8, 15, 8, 15);
        padding(v2ray, 8, 15, 8, 15);

        protocols.addView(slow,
                new LinearLayout.LayoutParams(0, dp(55), 1));

        View protocolGap = new View(this);
        protocols.addView(protocolGap, params(10, 1));

        protocols.addView(v2ray,
                new LinearLayout.LayoutParams(0, dp(55), 1));

        slow.setOnClickListener(v -> selectProtocol("SlowDNS"));
        v2ray.setOnClickListener(v -> selectProtocol("V2Ray"));

        content.addView(protocols);
        selectProtocol("SlowDNS");

        space(content, 29);

        // CONNECT BUTTON
        TextView connectCaption = label(
                "TAP TO START YOUR SESSION", 10,
                Color.rgb(155, 175, 220), true);
        content.addView(connectCaption);

        space(content, 15);

        LinearLayout connectOuter = vertical();
        connectOuter.setGravity(Gravity.CENTER);

        connect = label("⏻\nCONNECT", 22, WHITE, true);
        connect.setBackground(circleGradient(BLUE, PURPLE));
        connect.setElevation(dp(18));

        LinearLayout.LayoutParams connectParams = params(166, 166);
        connectParams.gravity = Gravity.CENTER;
        connectOuter.addView(connect, connectParams);

        content.addView(connectOuter);

        connect.setOnClickListener(v -> {
            if (!demoConnected) {
                startDemoSession();

                Toast.makeText(this,
                        "Demo mode only — VPN is not connected",
                        Toast.LENGTH_LONG).show();
            } else {
                stopDemoSession();
            }
        });

        space(content, 28);

        // SPEED STATISTICS
        addSectionTitle(content, "LIVE NETWORK STATISTICS");
        space(content, 11);

        LinearLayout stats = horizontal();

        stats.addView(statCard(
                "↑  UPLOAD", "--", "KB/s", CYAN));

        View statGap = new View(this);
        stats.addView(statGap, params(10, 1));

        stats.addView(statCard(
                "↓  DOWNLOAD", "--", "KB/s", PURPLE));

        content.addView(stats);

        space(content, 13);

        // CONNECTION DETAILS
        LinearLayout details = panel();

        TextView detailsTitle = label(
                "CONNECTION DETAILS", 11, CYAN, true);
        detailsTitle.setGravity(Gravity.LEFT);
        details.addView(detailsTitle);

        space(details, 9);

        connectionTimeValue = label(
                "00:00:00", 11, WHITE, true);
        pingValue = label(
                "-- ms", 11, WHITE, true);
        dataUsageValue = label(
                "Demo only", 11, GOLD, true);

        details.addView(infoRow(
                "Connection Time", connectionTimeValue));
        details.addView(infoRow(
                "Ping", pingValue));
        details.addView(infoRow(
                "Data Usage", dataUsageValue));

        content.addView(details);

        space(content, 23);

        // BOTTOM NAVIGATION
        LinearLayout nav = horizontal();

        nav.setBackground(shape(
                Color.rgb(10, 16, 39),
                Color.rgb(48, 65, 115), 20));

        padding(nav, 5, 12, 5, 12);

        nav.addView(navItem("⌂", "HOME", CYAN));
        nav.addView(navItem("⚙", "SETTINGS", WHITE));
        nav.addView(navItem("ⓘ", "ABOUT", WHITE));
        nav.addView(navItem("⋮", "MORE", WHITE));

        content.addView(nav);

        space(content, 16);

        TextView footer = label(
                "POWERED BY MH TUNNEL LITE", 9,
                Color.rgb(125, 145, 190), true);
        content.addView(footer);

        space(content, 8);

        TextView copyright = label(
                "PREMIUM NETWORK EXPERIENCE", 8,
                Color.rgb(90, 110, 155), false);
        content.addView(copyright);

        scroll.addView(content);
        root.addView(scroll);

        setContentView(root);
    }

    private void showProtocolMenu(View anchor) {
        android.widget.PopupMenu popup =
                new android.widget.PopupMenu(this, anchor);

        popup.getMenu().add("SlowDNS");

        popup.setOnMenuItemClickListener(item -> {
            selectProtocol("SlowDNS");
            Toast.makeText(this,
                    "SlowDNS selected",
                    Toast.LENGTH_SHORT).show();
            return true;
        });

        popup.show();
    }

    private void startDemoSession() {
        demoConnected = true;
        sessionStartElapsed = SystemClock.elapsedRealtime();

        status.setText("DEMO CONNECTED");
        statusSub.setText("Demo session running");
        connect.setText("⏻\nDISCONNECT");

        updateSessionTimer();
        timerHandler.removeCallbacks(timerRunnable);
        timerHandler.postDelayed(timerRunnable, 1000);
    }

    private void stopDemoSession() {
        demoConnected = false;
        timerHandler.removeCallbacks(timerRunnable);

        sessionStartElapsed = 0L;

        status.setText("DISCONNECTED");
        statusSub.setText("Ready to connect");
        connect.setText("⏻\nCONNECT");

        connectionTimeValue.setText("00:00:00");
        dataUsageValue.setText("Demo only");
    }

    private void updateSessionTimer() {
        if (!demoConnected || sessionStartElapsed == 0L) return;

        long elapsedSeconds =
                (SystemClock.elapsedRealtime() - sessionStartElapsed) / 1000L;

        long hours = elapsedSeconds / 3600;
        long minutes = (elapsedSeconds % 3600) / 60;
        long seconds = elapsedSeconds % 60;

        String time = String.format(
                java.util.Locale.US,
                "%02d:%02d:%02d",
                hours, minutes, seconds
        );

        connectionTimeValue.setText(time);
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (demoConnected) {
            updateSessionTimer();
            timerHandler.removeCallbacks(timerRunnable);
            timerHandler.postDelayed(timerRunnable, 1000);
        }
    }

    @Override
    protected void onPause() {
        timerHandler.removeCallbacks(timerRunnable);
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        timerHandler.removeCallbacks(timerRunnable);
        super.onDestroy();
    }

    private void selectProtocol(String protocol) {
        selected = protocol;

        slow.setBackground(shape(
                selected.equals("SlowDNS")
                        ? Color.rgb(15, 75, 125) : PANEL,
                selected.equals("SlowDNS")
                        ? CYAN : Color.rgb(50, 60, 100),
                14));

        v2ray.setBackground(shape(
                selected.equals("V2Ray")
                        ? Color.rgb(65, 40, 125) : PANEL,
                selected.equals("V2Ray")
                        ? PURPLE : Color.rgb(50, 60, 100),
                14));

        Toast.makeText(this,
                protocol + " selected",
                Toast.LENGTH_SHORT).show();
    }

    private LinearLayout statCard(
            String heading, String value, String unit, int accent) {

        LinearLayout card = panel();

        TextView title = label(heading, 10, accent, true);
        title.setGravity(Gravity.LEFT);
        card.addView(title);

        space(card, 9);

        LinearLayout valueRow = horizontal();

        TextView number = label(value, 20, WHITE, true);
        number.setGravity(Gravity.LEFT);
        valueRow.addView(number);

        TextView unitText = label(
                " " + unit, 9,
                Color.rgb(155, 175, 215), true);
        valueRow.addView(unitText);

        card.addView(valueRow);

        card.setLayoutParams(
                new LinearLayout.LayoutParams(0, -2, 1));

        return card;
    }

    private LinearLayout infoRow(String name, TextView right) {
        LinearLayout row = horizontal();

        TextView left = label(
                name, 11,
                Color.rgb(160, 180, 220), false);
        left.setGravity(Gravity.CENTER_VERTICAL | Gravity.LEFT);

        right.setGravity(Gravity.CENTER_VERTICAL | Gravity.RIGHT);

        row.addView(left,
                new LinearLayout.LayoutParams(0, dp(37), 1));
        row.addView(right);

        return row;
    }

    private LinearLayout navItem(
            String icon, String name, int color) {

        LinearLayout item = vertical();

        item.setGravity(Gravity.CENTER);

        item.addView(label(icon, 22, color, true));
        item.addView(label(name, 8, color, true));

        item.setLayoutParams(
                new LinearLayout.LayoutParams(0, -2, 1));

        item.setOnClickListener(v -> {
            if (!name.equals("HOME")) {
                Toast.makeText(this,
                        name + " screen coming later",
                        Toast.LENGTH_SHORT).show();
            }
        });

        return item;
    }
}
