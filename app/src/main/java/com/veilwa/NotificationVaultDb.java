package com.veilwa;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.List;

public final class NotificationVaultDb extends SQLiteOpenHelper {
    private static final String NAME = "veil_vault.db";
    private static final int VERSION = 1;

    public NotificationVaultDb(Context context) {
        super(context.getApplicationContext(), NAME, null, VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE notifications (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "posted_at INTEGER NOT NULL," +
                "package_name TEXT NOT NULL," +
                "sender TEXT NOT NULL," +
                "body TEXT NOT NULL," +
                "notification_key TEXT NOT NULL)");
        db.execSQL("CREATE INDEX idx_notifications_posted ON notifications(posted_at DESC)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // Version 1 only. Future migrations must preserve vault data.
    }

    public long insert(long postedAt, String packageName, String sender, String body, String key) {
        ContentValues values = new ContentValues();
        values.put("posted_at", postedAt);
        values.put("package_name", safe(packageName));
        values.put("sender", safe(sender));
        values.put("body", safe(body));
        values.put("notification_key", safe(key));
        return getWritableDatabase().insert("notifications", null, values);
    }

    public int count() {
        try (Cursor cursor = getReadableDatabase().rawQuery("SELECT COUNT(*) FROM notifications", null)) {
            return cursor.moveToFirst() ? cursor.getInt(0) : 0;
        }
    }

    public List<VaultEntry> recent(int limit) {
        List<VaultEntry> result = new ArrayList<>();
        int safeLimit = Math.max(1, Math.min(limit, 200));
        try (Cursor cursor = getReadableDatabase().query(
                "notifications",
                new String[]{"posted_at", "package_name", "sender", "body"},
                null, null, null, null,
                "posted_at DESC",
                Integer.toString(safeLimit))) {
            while (cursor.moveToNext()) {
                result.add(new VaultEntry(
                        cursor.getLong(0), cursor.getString(1), cursor.getString(2), cursor.getString(3)));
            }
        }
        return result;
    }

    public void clear() {
        getWritableDatabase().delete("notifications", null, null);
    }

    private static String safe(String value) {
        return value == null ? "" : value;
    }

    public record VaultEntry(long postedAt, String packageName, String sender, String body) {}
}

