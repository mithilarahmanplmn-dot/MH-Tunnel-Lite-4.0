
package com.mhtunnel.lite;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import android.util.Base64;

import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;

public class SlowDnsConfigActivity extends Activity {

    private final int BG = Color.rgb(3, 6, 22);
    private final int PANEL = Color.rgb(12, 19, 43);
    private final int CYAN = Color.rgb(0, 220, 255);
    private final int BLUE = Color.rgb(0, 105, 255);
    private final int PURPLE = Color.rgb(145, 65, 255);
    private final int WHITE = Color.WHITE;

    private EditText profileName;
    private EditText username;
    private EditText password;
    private EditText dns;
    private EditText nsServer;
    private EditText publicKey;

    private SharedPreferences prefs;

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
                GradientDrawable.Orientation.TL_BR,
                new int[]{first, second}
        );

        d.setCornerRadius(dp(radius));
        return d;
    }

    private TextView label(
            String value, int size, int color, boolean bold) {

        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);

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

    private void space(LinearLayout parent, int height) {
        View v = new View(this);

        parent.addView(v,
                new LinearLayout.LayoutParams(1, dp(height)));
    }

    private EditText createField(
            LinearLayout parent,
            String title,
            String hint,
            int inputType) {

        TextView heading = label(title, 11, CYAN, true);
        parent.addView(heading);

        space(parent, 7);

        EditText field = new EditText(this);
        field.setSingleLine(true);
        field.setTextSize(14);
        field.setTextColor(WHITE);
        field.setHintTextColor(Color.rgb(110, 130, 170));
        field.setHint(hint);
        field.setInputType(inputType);
        field.setPadding(dp(14), dp(12), dp(14), dp(12));

        field.setBackground(shape(
                Color.rgb(7, 13, 32),
                Color.rgb(35, 75, 135),
                13
        ));

        parent.addView(field,
                new LinearLayout.LayoutParams(-1, dp(52)));

        space(parent, 17);

        return field;
    }

    private SecretKey getSecretKey() throws Exception {

        KeyStore keyStore =
                KeyStore.getInstance("AndroidKeyStore");

        keyStore.load(null);

        String alias = "MH_TUNNEL_SLOWDNS_KEY";

        if (keyStore.containsAlias(alias)) {
            return (SecretKey) keyStore.getKey(alias, null);
        }

        KeyGenerator generator = KeyGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_AES,
                "AndroidKeyStore"
        );

        generator.init(
                new KeyGenParameterSpec.Builder(
                        alias,
                        KeyProperties.PURPOSE_ENCRYPT |
                                KeyProperties.PURPOSE_DECRYPT
                )
                        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                        .setEncryptionPaddings(
                                KeyProperties.ENCRYPTION_PADDING_NONE)
                        .setRandomizedEncryptionRequired(true)
                        .build()
        );

        return generator.generateKey();
    }

    private String encryptPassword(String value) throws Exception {

        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");

        cipher.init(
                Cipher.ENCRYPT_MODE,
                getSecretKey()
        );

        byte[] encrypted = cipher.doFinal(
                value.getBytes(StandardCharsets.UTF_8)
        );

        String iv = Base64.encodeToString(
                cipher.getIV(), Base64.NO_WRAP);

        String data = Base64.encodeToString(
                encrypted, Base64.NO_WRAP);

        return iv + "." + data;
    }

    private void saveConfig() {

        String name = profileName.getText().toString().trim();
        String user = username.getText().toString().trim();
        String pass = password.getText().toString();
        String dnsValue = dns.getText().toString().trim();
        String nsValue = nsServer.getText().toString().trim();
        String key = publicKey.getText().toString().trim();

        if (name.isEmpty() || user.isEmpty() ||
                pass.isEmpty() || dnsValue.isEmpty() ||
                nsValue.isEmpty() || key.isEmpty()) {

            Toast.makeText(this,
                    "Please fill all fields",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        try {

            String encryptedPassword = encryptPassword(pass);

            prefs.edit()
                    .putString("profile_name", name)
                    .putString("username", user)
                    .putString("password_encrypted", encryptedPassword)
                    .putString("dns", dnsValue)
                    .putString("ns_server", nsValue)
                    .putString("public_key", key)
                    .apply();

            Toast.makeText(this,
                    "SlowDNS Config Saved",
                    Toast.LENGTH_LONG).show();

        } catch (Exception e) {

            Toast.makeText(this,
                    "Secure save failed",
                    Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        prefs = getSharedPreferences(
                "MH_SLOWDNS_CONFIG",
                MODE_PRIVATE
        );

        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);

        LinearLayout root = vertical();
        root.setBackgroundColor(BG);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);

        LinearLayout content = vertical();
        content.setPadding(dp(20), dp(20), dp(20), dp(25));

        TextView title = label(
                "MH TUNNEL LITE", 22, CYAN, true);
        title.setGravity(Gravity.CENTER);
        content.addView(title);

        space(content, 7);

        TextView subtitle = label(
                "SLOWDNS CONFIG CREATOR", 12, WHITE, true);
        subtitle.setGravity(Gravity.CENTER);
        content.addView(subtitle);

        space(content, 25);

        LinearLayout card = vertical();
        card.setPadding(dp(17), dp(20), dp(17), dp(20));
        card.setBackground(shape(
                PANEL, Color.rgb(35, 75, 135), 20));

        card.addView(label(
                "CREATE NEW PROFILE", 14, CYAN, true));

        space(card, 22);

        profileName = createField(
                card, "PROFILE NAME",
                "Enter your profile name",
                InputType.TYPE_CLASS_TEXT);

        username = createField(
                card, "USERNAME",
                "Enter username",
                InputType.TYPE_CLASS_TEXT);

        password = createField(
                card, "PASSWORD",
                "Enter password",
                InputType.TYPE_CLASS_TEXT |
                        InputType.TYPE_TEXT_VARIATION_PASSWORD);

        dns = createField(
                card, "DNS",
                "Enter DNS",
                InputType.TYPE_CLASS_TEXT);

        nsServer = createField(
                card, "NS SERVER",
                "Enter NS Server",
                InputType.TYPE_CLASS_TEXT);

        publicKey = createField(
                card, "PUBLIC KEY",
                "Enter Public Key",
                InputType.TYPE_CLASS_TEXT);

        Button save = new Button(this);
        save.setText("SAVE SLOWDNS CONFIG");
        save.setTextColor(WHITE);
        save.setTextSize(13);
        save.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        save.setAllCaps(false);
        save.setBackground(gradient(BLUE, PURPLE, 15));

        card.addView(save,
                new LinearLayout.LayoutParams(-1, dp(55)));

        save.setOnClickListener(v -> saveConfig());

        space(card, 15);

        TextView note = label(
                "CONFIG IS STORED LOCALLY",
                10,
                Color.rgb(130, 155, 195),
                true
        );
        note.setGravity(Gravity.CENTER);
        card.addView(note);

        content.addView(card);

        space(content, 20);

        TextView footer = label(
                "POWERED BY MH TUNNEL LITE",
                9,
                Color.rgb(125, 145, 190),
                true
        );
        footer.setGravity(Gravity.CENTER);
        content.addView(footer);

        scroll.addView(content);
        root.addView(scroll);

        setContentView(root);
    }
}
