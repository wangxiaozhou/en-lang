package com.example.englishlearningapp;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import java.util.ArrayList;
import java.util.List;

public class HistoryDatabaseHelper extends SQLiteOpenHelper {

    private static final String DATABASE_NAME = "english_learning_app.db";
    private static final int DATABASE_VERSION = 2;

    private static final String TABLE_HISTORY = "history";
    private static final String COLUMN_ID = "id";
    private static final String COLUMN_QUESTION = "question";
    private static final String COLUMN_RESPONSE = "response";
    private static final String COLUMN_TIMESTAMP = "timestamp";
    private static final String COLUMN_SCREENSHOT_PATH = "screenshot_path";
    private static final String COLUMN_AUDIO_PATH = "audio_path";

    public HistoryDatabaseHelper(Context context) {
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        String createTable = "CREATE TABLE " + TABLE_HISTORY + " ("
                + COLUMN_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                + COLUMN_QUESTION + " TEXT, "
                + COLUMN_RESPONSE + " TEXT, "
                + COLUMN_TIMESTAMP + " INTEGER, "
                + COLUMN_SCREENSHOT_PATH + " TEXT, "
                + COLUMN_AUDIO_PATH + " TEXT)";
        db.execSQL(createTable);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_HISTORY);
        onCreate(db);
    }

    public void addHistoryItem(String question, String response, String screenshotPath, String audioPath) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(COLUMN_QUESTION, question);
        values.put(COLUMN_RESPONSE, response);
        values.put(COLUMN_TIMESTAMP, System.currentTimeMillis());
        values.put(COLUMN_SCREENSHOT_PATH, screenshotPath);
        values.put(COLUMN_AUDIO_PATH, audioPath);
        db.insert(TABLE_HISTORY, null, values);
        db.close();
    }
    
    // 保持向后兼容的方法
    public void addHistoryItem(String question, String response, String screenshotPath) {
        addHistoryItem(question, response, screenshotPath, null);
    }

    public List<HistoryItem> getAllHistoryItems() {
        List<HistoryItem> historyItems = new ArrayList<>();
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor cursor = db.query(TABLE_HISTORY, null, null, null, null, null, COLUMN_TIMESTAMP + " DESC");

        if (cursor.moveToFirst()) {
            do {
                int id = cursor.getInt(cursor.getColumnIndex(COLUMN_ID));
                String question = cursor.getString(cursor.getColumnIndex(COLUMN_QUESTION));
                String response = cursor.getString(cursor.getColumnIndex(COLUMN_RESPONSE));
                long timestamp = cursor.getLong(cursor.getColumnIndex(COLUMN_TIMESTAMP));
                String screenshotPath = cursor.getString(cursor.getColumnIndex(COLUMN_SCREENSHOT_PATH));
                String audioPath = cursor.getString(cursor.getColumnIndex(COLUMN_AUDIO_PATH));
                historyItems.add(new HistoryItem(id, question, response, timestamp, screenshotPath, audioPath));
            } while (cursor.moveToNext());
        }

        cursor.close();
        db.close();
        return historyItems;
    }

    public void deleteHistoryItem(int id) {
        SQLiteDatabase db = this.getWritableDatabase();
        db.delete(TABLE_HISTORY, COLUMN_ID + " = ?", new String[]{String.valueOf(id)});
        db.close();
    }

    public void deleteAllHistoryItems() {
        SQLiteDatabase db = this.getWritableDatabase();
        db.delete(TABLE_HISTORY, null, null);
        db.close();
    }
}