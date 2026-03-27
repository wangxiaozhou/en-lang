package com.example.englishlearningapp;

import android.content.Context;
import androidx.test.core.app.ApplicationProvider;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.assertEquals;

public class HistoryDatabaseHelperTest {

    private HistoryDatabaseHelper dbHelper;
    private Context context;

    @Before
    public void setUp() {
        context = ApplicationProvider.getApplicationContext();
        dbHelper = new HistoryDatabaseHelper(context);
    }

    @After
    public void tearDown() {
        dbHelper.deleteAllHistoryItems();
        dbHelper.close();
    }

    @Test
    public void testDatabaseInitialization() {
        assertNotNull("Database helper should be initialized", dbHelper);
    }

    @Test
    public void testAddHistoryItem() {
        // 添加一条历史记录
        String question = "What's this?";
        String response = "This is a book.";
        String screenshotPath = "";
        
        dbHelper.addHistoryItem(question, response, screenshotPath);
        
        // 验证历史记录是否添加成功
        List<HistoryItem> historyItems = dbHelper.getAllHistoryItems();
        assertNotNull("History items should not be null", historyItems);
        assertTrue("History items list should not be empty", historyItems.size() > 0);
        assertEquals("Question should match", question, historyItems.get(0).getQuestion());
        assertEquals("Response should match", response, historyItems.get(0).getResponse());
    }

    @Test
    public void testDeleteHistoryItem() {
        // 添加一条历史记录
        String question = "Test question";
        String response = "Test response";
        String screenshotPath = "";
        
        dbHelper.addHistoryItem(question, response, screenshotPath);
        
        // 获取历史记录
        List<HistoryItem> historyItems = dbHelper.getAllHistoryItems();
        int itemId = historyItems.get(0).getId();
        
        // 删除历史记录
        dbHelper.deleteHistoryItem(itemId);
        
        // 验证历史记录是否删除成功
        historyItems = dbHelper.getAllHistoryItems();
        assertTrue("History items list should be empty after deletion", historyItems.isEmpty());
    }

    @Test
    public void testDeleteAllHistoryItems() {
        // 添加多条历史记录
        for (int i = 0; i < 3; i++) {
            dbHelper.addHistoryItem("Question " + i, "Response " + i, "");
        }
        
        // 验证历史记录是否添加成功
        List<HistoryItem> historyItems = dbHelper.getAllHistoryItems();
        assertTrue("History items list should have 3 items", historyItems.size() == 3);
        
        // 删除所有历史记录
        dbHelper.deleteAllHistoryItems();
        
        // 验证历史记录是否删除成功
        historyItems = dbHelper.getAllHistoryItems();
        assertTrue("History items list should be empty after deletion", historyItems.isEmpty());
    }
}
