package com.mhtunnel.lite;

import android.app.Activity;
import android.os.Bundle;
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

    private final int BG = Color.rgb(5, 8, 24);
    private final int PANEL = Color.rgb(15, 20, 48);
    private final int CYAN = Color.rgb(25, 205, 255);
    private final int PURPLE = Color.rgb(135, 75, 255);
    private final int WHITE = Color.WHITE;
    private TextView status, connect, slow, v2ray;
    private String selected = "SlowDNS";
    private boolean demoConnected = false;

    int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    GradientDrawable shape(int color, int stroke, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radius));
        if (stroke != 0) d.setStroke(dp(1), stroke);
        return d;
    }

    GradientDrawable gradient(int first, int second, int radius) {
        GradientDrawable d = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{first, second}
        );
        d.setCornerRadius(dp(radius));
        return d;
    }

    TextView label(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return t;
    }

    LinearLayout vertical() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    LinearLayout horizontal() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    void space(LinearLayout parent, int height) {
        View v = new View(this);
        parent.addView(v, new LinearLayout.LayoutParams(1, dp(height)));
    }

    void padding(View view, int l, int t, int r, int b) {
        view.setPadding(dp(l), dp(t), dp(r), dp(b));
    }

    LinearLayout.LayoutParams params(int width, int height) {
        return new LinearLayout.LayoutParams(
                width == -1 ? -1 : dp(width),
                height == -1 ? -1 : dp(height)
        );
    }

    LinearLayout.LayoutParams weightParams() {
        return new LinearLayout.LayoutParams(0, -2, 1);
    }

    LinearLayout panel() {
        LinearLayout p = vertical();
        padding(p, 15, 15, 15, 15);
        p.setBackground(shape(PANEL, Color.rgb(42, 65, 115), 20));
        return p;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);

        LinearLayout root = vertical();
        root.setBackground(gradient(BG, Color.rgb(17, 10, 47), 0));

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);

        LinearLayout content = vertical();
        padding(content, 18, 15, 18, 18);

        // Header
        LinearLayout header = horizontal();

        TextView menu = label("☰", 25, CYAN, true);
        header.addView(menu, params(42, 48));

        LinearLayout brand = vertical();
        TextView brandName = label("MH TUNNEL LITE", 19, WHITE, true);
        brandName.setGravity(Gravity.CENTER_VERTICAL | Gravity.LEFT);
        TextView brandSub = label("PREMIUM VPN EXPERIENCE", 9, CYAN, true);
        brandSub.setGravity(Gravity.CENTER_VERTICAL | Gravity.LEFT);
        brand.addView(brandName);
        brand.addView(brandSub);
        header.addView(brand, new LinearLayout.LayoutParams(0, -2, 1));

        TextView bell = label("♧", 24, WHITE, true);
        header.addView(bell, params(42, 48));
        content.addView(header);

        space(content, 24);

        // Logo
        TextView logo = label("♛\nMH", 32, WHITE, true);
        logo.setBackground(gradient(PURPLE, Color.rgb(10, 105, 220), 35));
        logo.setElevation(dp(12));
        LinearLayout.LayoutParams logoParams = params(112, 112);
        logoParams.gravity = Gravity.CENTER;
        content.addView(logo, logoParams);

        space(content, 12);

        TextView title = label("MH TUNNEL LITE", 24, WHITE, true);
        content.addView(title);

        TextView tagline = label("FAST  •  SECURE  •  UNLIMITED", 11, CYAN, true);
        content.addView(tagline);

        space(content, 25);

        // Connection status
        LinearLayout statusCard = panel();
        LinearLayout statusRow = horizontal();

        TextView dot = label("●", 13, Color.rgb(255, 190, 70), true);
        statusRow.addView(dot, params(25, 30));

        status = label("DISCONNECTED", 14, WHITE, true);
        status.setGravity(Gravity.CENTER_VERTICAL | Gravity.LEFT);
        statusRow.addView(status, new LinearLayout.LayoutParams(0, -2, 1));

        TextView secure = label("VPN READY", 10, CYAN, true);
        statusRow.addView(secure);
        statusCard.addView(statusRow);
        content.addView(statusCard);

        space(content, 20);

        // Protocol selector
        TextView protocolTitle = label("SELECT PROTOCOL", 12, CYAN, true);
        protocolTitle.setGravity(Gravity.LEFT);
        content.addView(protocolTitle);
        space(content, 10);

        LinearLayout protocols = horizontal();

        slow = label("◈  SlowDNS", 14, WHITE, true);
        v2ray = label("◇  V2Ray", 14, WHITE, true);

        padding(slow, 10, 15, 10, 15);
        padding(v2ray, 10, 15, 10, 15);

        protocols.addView(slow, new LinearLayout.LayoutParams(0, dp(54), 1));
        View gap = new View(this);
        protocols.addView(gap, params(10, 1));
        protocols.addView(v2ray, new LinearLayout.LayoutParams(0, dp(54), 1));

        slow.setOnClickListener(v -> selectProtocol("SlowDNS"));
        v2ray.setOnClickListener(v -> selectProtocol("V2Ray"));

        content.addView(protocols);
        selectProtocol("SlowDNS");

        space(content, 26);

        // Connect button
        connect = label("⏻\nCONNECT", 23, WHITE, true);
        connect.setBackground(gradient(
                Color.rgb(20, 125, 255),
                Color.rgb(125, 45, 245), 100
        ));
        connect.setElevation(dp(14));

        LinearLayout.LayoutParams connectParams = params(174, 174);
        connectParams.gravity = Gravity.CENTER;
        content.addView(connect, connectParams);

        connect.setOnClickListener(v -> {
            demoConnected = !demoConnected;
            if (demoConnected) {
                status.setText("DEMO CONNECTED");
                connect.setText("⏻\nDISCONNECT");
                Toast.makeText(this,
                        "Demo mode only — VPN is not connected",
                        Toast.LENGTH_LONG).show();
            } else {
                status.setText("DISCONNECTED");
                connect.setText("⏻\nCONNECT");
            }
        });

        space(content, 25);

        // Speed cards
        LinearLayout stats = horizontal();
        stats.addView(statCard("↑  UPLOAD", "0.00 KB/s"));
        View statGap = new View(this);
        stats.addView(statGap, params(10, 1));
        stats.addView(statCard("↓  DOWNLOAD", "0.00 KB/s"));
        content.addView(stats);

        space(content, 12);

        LinearLayout details = panel();
        details.addView(infoRow("Connection Time", "00:00:00"));
        details.addView(infoRow("Ping", "-- ms"));
        details.addView(infoRow("Data Usage", "0.00 MB"));
        content.addView(details);

        space(content, 22);

        // Bottom navigation preview
        LinearLayout nav = horizontal();
        nav.setBackground(shape(Color.rgb(13, 17, 42),
                Color.rgb(45, 60, 110), 18));
        padding(nav, 5, 12, 5, 12);

        nav.addView(navItem("⌂", "HOME", CYAN));
        nav.addView(navItem("⚙", "SETTINGS", WHITE));
        nav.addView(navItem("ⓘ", "ABOUT", WHITE));
        nav.addView(navItem("⋮", "MORE", WHITE));
        content.addView(nav);

        space(content, 15);
        content.addView(label("YOUR PREMIUM VPN PARTNER", 10,
                Color.rgb(135, 155, 205), true));

        scroll.addView(content);
        root.addView(scroll);
        setContentView(root);
    }

    void selectProtocol(String protocol) {
        selected = protocol;

        slow.setBackground(shape(
                selected.equals("SlowDNS") ? Color.rgb(26, 80, 145) : PANEL,
                selected.equals("SlowDNS") ? CYAN : Color.rgb(50, 60, 100),
                14));

        v2ray.setBackground(shape(
                selected.equals("V2Ray") ? Color.rgb(65, 45, 135) : PANEL,
                selected.equals("V2Ray") ? PURPLE : Color.rgb(50, 60, 100),
                14));

        Toast.makeText(this, protocol + " selected", Toast.LENGTH_SHORT).show();
    }

    LinearLayout statCard(String heading, String value) {
        LinearLayout card = panel();
        card.addView(label(heading, 10, CYAN, true));
        space(card, 8);
        card.addView(label(value, 17, WHITE, true));
        card.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
        return card;
    }

    LinearLayout infoRow(String name, String value) {
        LinearLayout row = horizontal();
        TextView left = label(name, 12,
                Color.rgb(165, 180, 220), false);
        left.setGravity(Gravity.CENTER_VERTICAL | Gravity.LEFT);
        TextView right = label(value, 12, WHITE, true);
        right.setGravity(Gravity.CENTER_VERTICAL | Gravity.RIGHT);
        row.addView(left, new LinearLayout.LayoutParams(0, dp(35), 1));
        row.addView(right);
        return row;
    }

    LinearLayout navItem(String icon, String name, int color) {
        LinearLayout item = vertical();
        item.addView(label(icon, 22, color, true));
        item.addView(label(name, 9, color, true));
        item.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
        return item;
    }
}
