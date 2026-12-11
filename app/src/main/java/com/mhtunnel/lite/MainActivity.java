
package com.mhtunnel.lite;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.VpnService;
import android.os.Build;
import android.os.Bundle;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.PopupMenu;

public class MainActivity extends Activity {

    private static final int VPN_PERMISSION_REQUEST = 1001;

    private final int BG = Color.rgb(2, 5, 20);
    private final int PANEL = Color.rgb(5, 15, 40);
    private final int CYAN = Color.rgb(0, 225, 255);
    private final int BLUE = Color.rgb(0, 100, 255);
    private final int GREEN = Color.rgb(0, 235, 100);
    private final int PURPLE = Color.rgb(170, 30, 255);
    private final int WHITE = Color.WHITE;

    private TextView status;
    private TextView statusSub;
    private TextView connect;
    private TextView protocolValue;
    private TextView serverValue;

    private String selected = "SSH Direct";
    private boolean vpnStateReceiverRegistered;

    private final BroadcastReceiver vpnStateReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent == null || !MhTunnelVpnService.ACTION_STATE.equals(intent.getAction())) {
                return;
            }
            String state = intent.getStringExtra(MhTunnelVpnService.EXTRA_STATE);
            if (state == null) return;

            if (MhTunnelVpnService.STATE_STOPPED.equals(state)) {
                showVpnStatus("DISCONNECTED", "VPN service stopped");
            } else if (MhTunnelVpnService.STATE_PERMISSION_REQUIRED.equals(state)) {
                showVpnStatus("DISCONNECTED", "VPN permission is required");
            } else if (MhTunnelVpnService.STATE_READY_NO_ENGINE.equals(state)) {
                showVpnStatus("NOT CONNECTED", "Permission granted; tunnel engine is not attached");
            } else if (MhTunnelVpnService.STATE_ERROR.equals(state)) {
                showVpnStatus("DISCONNECTED", "VPN service could not start");
            }
        }
    };

    private void showVpnStatus(String title, String detail) {
        if (status != null) status.setText(title);
        if (statusSub != null) statusSub.setText(detail);
    }

    @Override
    protected void onStart() {
        super.onStart();
        IntentFilter filter = new IntentFilter(MhTunnelVpnService.ACTION_STATE);
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(vpnStateReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(vpnStateReceiver, filter);
        }
        vpnStateReceiverRegistered = true;
    }

    @Override
    protected void onStop() {
        if (vpnStateReceiverRegistered) {
            unregisterReceiver(vpnStateReceiver);
            vpnStateReceiverRegistered = false;
        }
        super.onStop();
    }

    private int dp(float value) {
        return (int) (value *
                getResources().getDisplayMetrics().density + 0.5f);
    }

    private GradientDrawable shape(
            int color, int stroke, int radius) {

        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radius));

        if (stroke != 0) {
            d.setStroke(dp(1), stroke);
        }

        return d;
    }

    private GradientDrawable gradient(
            int first, int second, int radius) {

        GradientDrawable d = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{first, second});

        d.setCornerRadius(dp(radius));
        return d;
    }

    private TextView text(
            String value, int size, int color, boolean bold) {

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

    private void pad(View v, int l, int t, int r, int b) {
        v.setPadding(dp(l), dp(t), dp(r), dp(b));
    }

    private LinearLayout.LayoutParams lp(int w, int h) {
        return new LinearLayout.LayoutParams(
                w == -1 ? -1 : dp(w),
                h == -1 ? -1 : dp(h));
    }

    private void gap(LinearLayout parent, int height) {
        View v = new View(this);
        parent.addView(v, lp(1, height));
    }

    private LinearLayout card() {
        LinearLayout l = vertical();
        pad(l, 15, 13, 15, 13);
        l.setBackground(shape(PANEL,
                Color.rgb(35, 65, 125), 22));
        return l;
    }

    private void section(
            LinearLayout parent, String title) {

        TextView t = text(title, 12, CYAN, true);
        t.setGravity(Gravity.LEFT | Gravity.CENTER_VERTICAL);
        parent.addView(t);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(BG);

        LinearLayout root = vertical();
        pad(root, 17, 13, 17, 18);

        scroll.addView(root);

        // HEADER

        LinearLayout header = horizontal();

        TextView menu = text("☰", 25, WHITE, true);
        menu.setBackground(shape(PANEL,
                Color.rgb(20, 75, 145), 12));
        header.addView(menu, lp(43, 45));

        TextView logo = text("♛\nMH", 17, CYAN, true);
        header.addView(logo, lp(53, 55));

        LinearLayout brand = vertical();

        TextView brandName = text(
                "MH Tunnel Lite", 19, WHITE, true);
        brandName.setGravity(Gravity.LEFT);

        TextView brandSub = text(
                "Fast • Secure • Private", 9, CYAN, true);
        brandSub.setGravity(Gravity.LEFT);

        brand.addView(brandName);
        brand.addView(brandSub);

        header.addView(brand,
                new LinearLayout.LayoutParams(0, -2, 1));

        TextView version = text("4.0", 13, WHITE, true);
        version.setBackground(gradient(BLUE, CYAN, 30));
        pad(version, 13, 7, 13, 7);
        header.addView(version);

        TextView more = text("⋮", 27, WHITE, true);
        header.addView(more, lp(35, 45));
        more.setOnClickListener(v -> showMenu(more));

        root.addView(header);

        gap(root, 18);

        // WORLD MAP AND SHIELD AREA

        FrameLayout hero = new FrameLayout(this);
        hero.setLayoutParams(lp(-1, 330));

        TextView world = text("🌐", 205,
                Color.rgb(0, 90, 190), true);
        world.setAlpha(0.34f);

        FrameLayout.LayoutParams worldParams =
                new FrameLayout.LayoutParams(-1, -1);
        worldParams.gravity = Gravity.CENTER;
        hero.addView(world, worldParams);

        LinearLayout center = vertical();
        center.setGravity(Gravity.CENTER);

        TextView shield = text(
                "⬡", 112, CYAN, true);

        shield.setBackground(shape(
                Color.rgb(3, 17, 48),
                CYAN, 100));

        shield.setElevation(dp(14));

        LinearLayout.LayoutParams shieldParams =
                lp(174, 174);
        shieldParams.gravity = Gravity.CENTER;
        center.addView(shield, shieldParams);

        TextView lock = text("🔒", 42, WHITE, true);
        FrameLayout shieldFrame = new FrameLayout(this);
        shieldFrame.addView(lock,
                new FrameLayout.LayoutParams(-1, -1));
        shieldFrame.setBackground(shape(
                Color.TRANSPARENT, 0, 100));

        shield.setOnClickListener(v -> requestVpnPermission());

        gap(center, 14);

        status = text("DISCONNECTED", 24, WHITE, true);
        center.addView(status);

        statusSub = text(
                "Tap to connect...", 13, CYAN, true);
        center.addView(statusSub);

        FrameLayout.LayoutParams centerParams =
                new FrameLayout.LayoutParams(-1, -1);
        centerParams.gravity = Gravity.CENTER;
        hero.addView(center, centerParams);

        root.addView(hero);

        // PROTOCOL AND SERVER CARD

        LinearLayout connection = card();

        LinearLayout protocolRow = horizontal();

        TextView serverIcon = text("▤", 34, CYAN, true);
        protocolRow.addView(serverIcon, lp(65, 65));

        LinearLayout protocolText = vertical();
        pad(protocolText, 12, 0, 0, 0);

        protocolText.addView(text(
                "Protocol", 13, CYAN, true));

        protocolValue = text(
                selected, 20, WHITE, true);
        protocolValue.setGravity(Gravity.LEFT);
        protocolText.addView(protocolValue);

        protocolRow.addView(protocolText,
                new LinearLayout.LayoutParams(0, -2, 1));

        TextView arrow = text("›", 35, WHITE, true);
        protocolRow.addView(arrow, lp(35, 50));

        connection.addView(protocolRow);

        View line = new View(this);
        line.setBackgroundColor(
                Color.rgb(40, 65, 115));
        connection.addView(line, lp(-1, 1));

        gap(connection, 10);

        LinearLayout serverRow = horizontal();

        TextView globe = text("◎", 31, CYAN, true);
        serverRow.addView(globe, lp(65, 42));

        LinearLayout serverText = vertical();
        pad(serverText, 12, 0, 0, 0);

        serverText.addView(text(
                "Server", 13, CYAN, true));

        serverValue = text(
                "Not Selected", 15,
                Color.rgb(165, 180, 215), true);
        serverValue.setGravity(Gravity.LEFT);

        serverText.addView(serverValue);
        serverRow.addView(serverText);

        connection.addView(serverRow);

        root.addView(connection);

        View.OnClickListener protocolClick =
                v -> showProtocolMenu(v);

        connection.setOnClickListener(protocolClick);
        protocolValue.setOnClickListener(protocolClick);

        gap(root, 18);

        // CONNECT BUTTON

        connect = text(
                "ϟ   CONNECT", 24, WHITE, true);

        connect.setBackground(gradient(BLUE, CYAN, 60));
        connect.setElevation(dp(10));

        LinearLayout.LayoutParams connectParams =
                lp(-1, 76);
        root.addView(connect, connectParams);

        connect.setOnClickListener(
                v -> requestVpnPermission());

        gap(root, 18);

        // STATISTICS

        LinearLayout row1 = horizontal();

        row1.addView(statCard(
                "↓", "Download", "-- KB/s", CYAN),
                new LinearLayout.LayoutParams(0, dp(105), 1));

        View gap1 = new View(this);
        row1.addView(gap1, lp(9, 1));

        row1.addView(statCard(
                "↑", "Upload", "-- KB/s", GREEN),
                new LinearLayout.LayoutParams(0, dp(105), 1));

        root.addView(row1);

        gap(root, 10);

        LinearLayout row2 = horizontal();

        row2.addView(statCard(
                "◷", "Duration", "00:00:00", PURPLE),
                new LinearLayout.LayoutParams(0, dp(105), 1));

        View gap2 = new View(this);
        row2.addView(gap2, lp(9, 1));

        row2.addView(statCard(
                "▤", "Data Used", "--", GREEN),
                new LinearLayout.LayoutParams(0, dp(105), 1));

        root.addView(row2);

        gap(root, 19);

        // BOTTOM NAVIGATION

        LinearLayout nav = horizontal();

        nav.setBackground(shape(
                Color.rgb(5, 13, 35),
                Color.rgb(25, 70, 145), 23));

        pad(nav, 5, 12, 5, 12);

        nav.addView(navItem("⌂", "Home", CYAN));
        nav.addView(navItem("▰", "Profiles", WHITE));
        nav.addView(navItem("⚙", "Settings", WHITE));
        nav.addView(navItem("ⓘ", "About", WHITE));

        root.addView(nav);

        gap(root, 15);

        TextView footer = text(
                "Mahamudul Hasan Apps", 13,
                Color.rgb(100, 220, 255), true);
        root.addView(footer);

        TextView footer2 = text(
                "♛  Powered by MH Tunnel Lite  ♛",
                11, WHITE, true);
        root.addView(footer2);

        setContentView(scroll);
    }

    private LinearLayout statCard(
            String icon, String heading,
            String value, int accent) {

        LinearLayout box = card();
        box.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout top = horizontal();

        top.addView(text(icon, 25, accent, true),
                lp(35, 35));

        TextView title = text(
                heading, 13, accent, true);
        title.setGravity(Gravity.LEFT);

        top.addView(title);

        box.addView(top);

        TextView number = text(
                value, 17, WHITE, true);
        number.setGravity(Gravity.LEFT);
        box.addView(number);

        return box;
    }

    private LinearLayout navItem(
            String icon, String name, int color) {

        LinearLayout item = vertical();
        item.setGravity(Gravity.CENTER);

        item.addView(text(icon, 25, color, true));
        item.addView(text(name, 11, color, true));

        item.setLayoutParams(
                new LinearLayout.LayoutParams(0, -2, 1));

        item.setOnClickListener(v -> {
            if (name.equals("Home")) {
                return;
            }

            Toast.makeText(this,
                    name + " screen coming soon",
                    Toast.LENGTH_SHORT).show();
        });

        return item;
    }

    private void showMenu(View anchor) {
        PopupMenu popup = new PopupMenu(this, anchor);

        popup.getMenu().add("Select Protocol");
        popup.getMenu().add("Create SlowDNS Config");

        popup.setOnMenuItemClickListener(item -> {
            if (item.getTitle().toString()
                    .equals("Create SlowDNS Config")) {

                startActivity(new Intent(
                        this, SlowDnsConfigActivity.class));
                return true;
            }

            showProtocolMenu(anchor);
            return true;
        });

        popup.show();
    }

    private void showProtocolMenu(View anchor) {
        PopupMenu popup = new PopupMenu(this, anchor);

        popup.getMenu().add("SSH Direct");
        popup.getMenu().add("SlowDNS");
        popup.getMenu().add("V2Ray");

        popup.setOnMenuItemClickListener(item -> {
            selectProtocol(item.getTitle().toString());
            return true;
        });

        popup.show();
    }

    private void selectProtocol(String protocol) {
        selected = protocol;
        protocolValue.setText(protocol);

        Toast.makeText(this,
                protocol + " selected",
                Toast.LENGTH_SHORT).show();
    }

    private void requestVpnPermission() {
        Intent permissionIntent = VpnService.prepare(this);

        if (permissionIntent != null) {
            startActivityForResult(
                    permissionIntent,
                    VPN_PERMISSION_REQUEST);
        } else {
            showPermissionGranted();
        }
    }

    @Override
    protected void onActivityResult(
            int requestCode,
            int resultCode,
            Intent data) {

        super.onActivityResult(
                requestCode, resultCode, data);

        if (requestCode == VPN_PERMISSION_REQUEST) {
            if (resultCode == RESULT_OK) {
                showPermissionGranted();
            } else {
                status.setText("DISCONNECTED");
                statusSub.setText("VPN permission denied");
                Toast.makeText(this,
                        "VPN permission was not granted",
                        Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void showPermissionGranted() {
        Intent serviceIntent =
                new Intent(this, MhTunnelVpnService.class);

        serviceIntent.setAction(
                MhTunnelVpnService.ACTION_START);

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(serviceIntent);
            } else {
                startService(serviceIntent);
            }

            showVpnStatus("STARTING", "Waiting for VPN service status");

            Toast.makeText(this,
                    "Tunnel engine is not connected yet",
                    Toast.LENGTH_LONG).show();

        } catch (Exception error) {
            showVpnStatus("DISCONNECTED", "Service could not start");

            Toast.makeText(this,
                    "Service error: " + error.getMessage(),
                    Toast.LENGTH_LONG).show();
        }
    }
}
