package com.veilwa;

import android.app.Activity;
import android.app.AlertDialog;
import android.annotation.SuppressLint;
import android.content.ClipData;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@SuppressLint("SetTextI18n")
public final class ShareSanitizerActivity extends Activity {
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final ArrayList<Uri> prepared = new ArrayList<>();
    private String sourceMime = "application/octet-stream";
    private LinearLayout root;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(24), dp(24), dp(24), dp(24));
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView title = new TextView(this);
        title.setText("Preparing private share…");
        title.setTextSize(22);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        root.addView(title, matchWrap());
        ProgressBar progress = new ProgressBar(this);
        root.addView(progress, wrapWrap());
        TextView note = new TextView(this);
        note.setText("Images are re-encoded to remove embedded metadata. Other files are copied under neutral names. The original is never modified.");
        note.setPadding(0, dp(16), 0, 0);
        root.addView(note, matchWrap());
        setContentView(root);

        List<Uri> incoming = incomingUris(getIntent());
        sourceMime = getIntent().getType() == null ? "application/octet-stream" : getIntent().getType();
        if (incoming.isEmpty()) {
            showError("No readable file was shared to VeilWA.");
            return;
        }
        worker.execute(() -> {
            try {
                int index = 1;
                for (Uri uri : incoming) prepared.add(sanitize(uri, index++));
                if (sourceMime.startsWith("image/")) sourceMime = "image/jpeg";
                runOnUiThread(this::showTargets);
            } catch (Exception error) {
                runOnUiThread(() -> showError("Could not prepare this share: " + safeMessage(error)));
            }
        });
    }

    private void showTargets() {
        root.removeAllViews();
        TextView title = new TextView(this);
        title.setText("Share sanitized copy");
        title.setTextSize(24);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        root.addView(title, matchWrap());
        addTargetButton("WhatsApp", PackageUtils.WHATSAPP);
        addTargetButton("WhatsApp Business", PackageUtils.WHATSAPP_BUSINESS);
        Button chooser = button("Choose another app");
        chooser.setOnClickListener(view -> sendTo(null));
        root.addView(chooser, matchWrap());
        TextView detail = new TextView(this);
        detail.setText(prepared.size() + " sanitized file(s) ready. Copies are kept only in VeilWA's temporary cache.");
        detail.setPadding(0, dp(18), 0, 0);
        root.addView(detail, matchWrap());
    }

    private void addTargetButton(String label, String packageName) {
        Button button = button(label);
        boolean installed = PackageUtils.isInstalled(this, packageName);
        button.setEnabled(installed);
        if (!installed) button.setText(label + " (not installed)");
        button.setOnClickListener(view -> sendTo(packageName));
        root.addView(button, matchWrap());
    }

    private void sendTo(String packageName) {
        Intent share = new Intent(prepared.size() == 1 ? Intent.ACTION_SEND : Intent.ACTION_SEND_MULTIPLE);
        share.setType(sourceMime);
        share.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        if (prepared.size() == 1) {
            share.putExtra(Intent.EXTRA_STREAM, prepared.get(0));
            share.setClipData(ClipData.newUri(getContentResolver(), "sanitized", prepared.get(0)));
        } else {
            share.putParcelableArrayListExtra(Intent.EXTRA_STREAM, prepared);
            ClipData clip = ClipData.newUri(getContentResolver(), "sanitized", prepared.get(0));
            for (int i = 1; i < prepared.size(); i++) clip.addItem(new ClipData.Item(prepared.get(i)));
            share.setClipData(clip);
        }
        if (packageName != null) share.setPackage(packageName);
        try {
            startActivity(packageName == null ? Intent.createChooser(share, "Share sanitized copy") : share);
            finish();
        } catch (Exception error) {
            showError("The selected app could not accept this share.");
        }
    }

    private Uri sanitize(Uri source, int index) throws IOException {
        File directory = new File(getCacheDir(), "sanitized");
        if (!directory.exists() && !directory.mkdirs()) throw new IOException("Cannot create cache directory");
        String extension = extensionOf(source);
        boolean image = sourceMime.startsWith("image/") || List.of("jpg", "jpeg", "png", "webp").contains(extension);
        String outputExtension = image ? "jpg" : (extension.trim().isEmpty() ? "bin" : extension);
        File output = new File(directory, "veilwa-share-" + System.currentTimeMillis() + "-" + index + "." + outputExtension);
        if (image) {
            try (InputStream input = getContentResolver().openInputStream(source)) {
                Bitmap bitmap = BitmapFactory.decodeStream(input);
                if (bitmap == null) throw new IOException("Image decoder rejected the file");
                try (FileOutputStream stream = new FileOutputStream(output)) {
                    if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 92, stream)) throw new IOException("Image encoder failed");
                } finally {
                    bitmap.recycle();
                }
            }
        } else {
            try (InputStream input = getContentResolver().openInputStream(source);
                 FileOutputStream outputStream = new FileOutputStream(output)) {
                if (input == null) throw new IOException("The source is not readable");
                byte[] buffer = new byte[16 * 1024];
                int read;
                while ((read = input.read(buffer)) != -1) outputStream.write(buffer, 0, read);
            }
        }
        return new Uri.Builder()
                .scheme("content")
                .authority(BuildConfig.APPLICATION_ID + ".files")
                .appendPath(output.getName())
                .build();
    }

    private String extensionOf(Uri uri) {
        String name = null;
        try (android.database.Cursor cursor = getContentResolver().query(
                uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) name = cursor.getString(0);
        } catch (Exception ignored) {
        }
        if (name == null) name = uri.getLastPathSegment();
        if (name == null || !name.contains(".")) return "";
        return name.substring(name.lastIndexOf('.') + 1).replaceAll("[^A-Za-z0-9]", "").toLowerCase(Locale.ROOT);
    }

    private static List<Uri> incomingUris(Intent intent) {
        ArrayList<Uri> result = new ArrayList<>();
        if (Intent.ACTION_SEND_MULTIPLE.equals(intent.getAction())) {
            ArrayList<Uri> values;
            if (android.os.Build.VERSION.SDK_INT >= 33) {
                values = intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri.class);
            } else {
                values = intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM);
            }
            if (values != null) result.addAll(values);
        } else {
            Uri value;
            if (android.os.Build.VERSION.SDK_INT >= 33) {
                value = intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri.class);
            } else {
                value = intent.getParcelableExtra(Intent.EXTRA_STREAM);
            }
            if (value != null) result.add(value);
        }
        return result;
    }

    private void showError(String message) {
        new AlertDialog.Builder(this).setTitle("Private share unavailable").setMessage(message)
                .setPositiveButton("Close", (dialog, which) -> finish()).setCancelable(false).show();
    }

    private Button button(String text) {
        Button button = new Button(this);
        button.setText(text);
        button.setAllCaps(false);
        button.setPadding(dp(12), dp(10), dp(12), dp(10));
        return button;
    }

    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }
    private ViewGroup.LayoutParams matchWrap() { return new LinearLayout.LayoutParams(-1, -2); }
    private ViewGroup.LayoutParams wrapWrap() { return new LinearLayout.LayoutParams(-2, -2); }
    private static String safeMessage(Exception error) { return error.getMessage() == null ? error.getClass().getSimpleName() : error.getMessage(); }

    @Override
    protected void onDestroy() {
        worker.shutdownNow();
        super.onDestroy();
    }
}
