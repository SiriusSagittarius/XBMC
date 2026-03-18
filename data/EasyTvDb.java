package app.easytv.org.data;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import app.easytv.org.sec.CryptoHelper;

public class EasyTvDb extends SQLiteOpenHelper {

    private static final String DATABASE_NAME = "easytv.db";
    private static final int DATABASE_VERSION = 5;
    private static EasyTvDb instance;

    public static synchronized EasyTvDb get(Context ctx) {
        if (instance == null) {
            instance = new EasyTvDb(ctx.getApplicationContext());
        }
        return instance;
    }

    private EasyTvDb(Context context) {
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        // History
        db.execSQL("CREATE TABLE IF NOT EXISTS history (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "favicon TEXT," +
                "url TEXT NOT NULL," +
                "titel TEXT," +
                "ts INTEGER DEFAULT (strftime('%s','now')))");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_history_url ON history(url)");

        // Favorites
        db.execSQL("CREATE TABLE IF NOT EXISTS favorites (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "favicon TEXT," +
                "url TEXT NOT NULL UNIQUE," +
                "titel TEXT," +
                "ts INTEGER DEFAULT (strftime('%s','now')))");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_fav_url ON favorites(url)");

        // Clipboard
        db.execSQL("CREATE TABLE IF NOT EXISTS clipboard (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "entry TEXT NOT NULL UNIQUE," +
                "ts INTEGER DEFAULT (strftime('%s','now')))");

        // EasyInfo
        db.execSQL("CREATE TABLE IF NOT EXISTS easyinfo (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "ekey TEXT NOT NULL UNIQUE," +
                "evalue TEXT NOT NULL," +
                "ts INTEGER DEFAULT (strftime('%s','now')))");
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS idx_easyinfo_key ON easyinfo(ekey)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // Keine Upgrade-Schritte nötig für Webview Settings
    }

    /* ---------- HISTORY ---------- */
    public long addHistory(String favicon, String url, String titel) {
        ContentValues v = new ContentValues();
        v.put("favicon", favicon);
        v.put("url", url);
        v.put("titel", titel);
        return getWritableDatabase().insert("history", null, v);
    }

    public Cursor getHistoryDesc() {
        return getReadableDatabase().rawQuery(
                "SELECT id,favicon,url,titel,ts FROM history ORDER BY ts DESC", null);
    }

    public int clearHistory() {
        return getWritableDatabase().delete("history", null, null);
    }

    public int deleteHistoryItem(long id) {
        return getWritableDatabase().delete("history", "id=?", new String[]{String.valueOf(id)});
    }

    /* ---------- FAVORITES ---------- */
    public long upsertFavorite(String favicon, String url, String titel) {
        ContentValues v = new ContentValues();
        v.put("favicon", favicon);
        v.put("url", url);
        v.put("titel", titel);
        return getWritableDatabase().insertWithOnConflict(
                "favorites", null, v, SQLiteDatabase.CONFLICT_REPLACE);
    }

    public int clearFavorites() {
        return getWritableDatabase().delete("favorites", null, null);
    }

    public int deleteFavoritesItem(long id) {
        return getWritableDatabase().delete("favorites", "id=?", new String[]{String.valueOf(id)});
    }

    public long insertFavoriteIfAbsent(String favicon, String url, String titel) {
        ContentValues v = new ContentValues();
        v.put("favicon", favicon);
        v.put("url", url);
        v.put("titel", titel);
        return getWritableDatabase().insertWithOnConflict(
                "favorites", null, v, SQLiteDatabase.CONFLICT_IGNORE);
    }

    public Cursor getFavoritesAsc() {
        return getReadableDatabase().rawQuery(
                "SELECT id,favicon,url,titel,ts FROM favorites ORDER BY titel COLLATE NOCASE ASC", null);
    }

    /* ---------- CLIPBOARD ---------- */
    public long addClipboardEntry(String text) {
        ContentValues v = new ContentValues();
        v.put("entry", text);
        return getWritableDatabase().insertWithOnConflict(
                "clipboard", null, v, SQLiteDatabase.CONFLICT_IGNORE);
    }

    public int deleteClipboardEntry(long id) {
        return getWritableDatabase().delete("clipboard", "id=?", new String[]{String.valueOf(id)});
    }

    public Cursor getClipboardDesc() {
        return getReadableDatabase().rawQuery(
                "SELECT id,entry,ts FROM clipboard ORDER BY ts DESC", null);
    }

    public int clearClipboard() {
        return getWritableDatabase().delete("clipboard", null, null);
    }

    /* ---------- EASYINFO ---------- */
    public long putEasyInfo(String key, String value) {
        try {
            String enc = CryptoHelper.encrypt(value);
            ContentValues v = new ContentValues();
            v.put("ekey", key);
            v.put("evalue", enc);
            return getWritableDatabase().insertWithOnConflict(
                    "easyinfo", null, v, SQLiteDatabase.CONFLICT_REPLACE);
        } catch (Exception e) {
            throw new RuntimeException("Encrypt failed", e);
        }
    }

    public String getEasyInfo(String key) {
        Cursor c = getReadableDatabase().query("easyinfo",
                new String[]{"evalue"}, "ekey=?", new String[]{key},
                null, null, null);
        try {
            if (!c.moveToFirst()) return null;
            String enc = c.getString(0);
            try {
                return CryptoHelper.decrypt(enc);
            } catch (Exception e) {
                return enc;
            }
        } finally {
            c.close();
        }
    }

    public int removeEasyInfo(String key) {
        return getWritableDatabase().delete("easyinfo", "ekey=?", new String[]{key});
    }
}
