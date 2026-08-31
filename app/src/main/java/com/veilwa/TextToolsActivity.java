package com.veilwa;

import android.app.Activity;
import android.annotation.SuppressLint;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

@SuppressLint("SetTextI18n")
public final class TextToolsActivity extends Activity {
    private EditText editor;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(20), dp(20), dp(20));

        TextView title = new TextView(this);
        title.setText("VeilWA text tools");
        title.setTextSize(24);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        root.addView(title, matchWrap());

        editor = new EditText(this);
        CharSequence selected = getIntent().getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT);
        if (selected == null) selected = getIntent().getStringExtra(Intent.EXTRA_TEXT);
        editor.setText(selected == null ? "" : selected);
        editor.setMinLines(5);
        editor.setGravity(android.view.Gravity.TOP);
        root.addView(editor, new LinearLayout.LayoutParams(-1, 0, 1));

        Button clean = button("Clean formatting");
        clean.setOnClickListener(view -> editor.setText(cleanText(editor.getText().toString())));
        root.addView(clean, matchWrap());

        Button copy = button("Copy locally");
        copy.setOnClickListener(view -> {
            getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("VeilWA text", editor.getText()));
            Toast.makeText(this, "Copied", Toast.LENGTH_SHORT).show();
        });
        root.addView(copy, matchWrap());

        Button translate = button("Choose translation app (shares text)");
        translate.setOnClickListener(view -> translate());
        root.addView(translate, matchWrap());

        TextView note = new TextView(this);
        note.setText("Cleaning and copying stay on-device. Translation sends the text to the app or service you choose.");
        note.setPadding(0, dp(12), 0, 0);
        root.addView(note, matchWrap());
        setContentView(root);
    }

    private void translate() {
        String text = editor.getText().toString();
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            Intent translate = new Intent(Intent.ACTION_TRANSLATE);
            translate.putExtra(Intent.EXTRA_TEXT, text);
            translate.setType("text/plain");
            try {
                startActivity(Intent.createChooser(translate, "Translate with"));
                return;
            } catch (Exception ignored) {
                // Fall through to an explicit web chooser when no translation app is present.
            }
        }
        Uri web = Uri.parse("https://translate.google.com/?sl=auto&tl=en&text=" + Uri.encode(text) + "&op=translate");
        startActivity(Intent.createChooser(new Intent(Intent.ACTION_VIEW, web), "Open translator"));
    }

    static String cleanText(String source) {
        if (source == null) return "";
        return source.replace('\u00A0', ' ')
                .replaceAll("[\\t\\x0B\\f\\r]+", " ")
                .replaceAll(" +", " ")
                .replaceAll(" *\\n *", "\n")
                .trim();
    }

    private Button button(String text) {
        Button button = new Button(this);
        button.setText(text);
        button.setAllCaps(false);
        return button;
    }
    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }
    private ViewGroup.LayoutParams matchWrap() { return new LinearLayout.LayoutParams(-1, -2); }
}
