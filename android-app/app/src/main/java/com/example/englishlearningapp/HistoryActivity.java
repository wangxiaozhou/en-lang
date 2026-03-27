package com.example.englishlearningapp;

import androidx.appcompat.app.AppCompatActivity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;
import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;

public class HistoryActivity extends AppCompatActivity {

    private ListView historyListView;
    private TextView emptyHistoryTextView;
    private Button clearAllButton;
    private HistoryDatabaseHelper dbHelper;
    private List<HistoryItem> historyItems;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // 隐藏ActionBar
        if (getSupportActionBar() != null) {
            getSupportActionBar().hide();
        }
        try {
            setContentView(R.layout.activity_history);

            historyListView = findViewById(R.id.historyListView);
            emptyHistoryTextView = findViewById(R.id.emptyHistoryTextView);
            clearAllButton = findViewById(R.id.clearAllButton);
            dbHelper = new HistoryDatabaseHelper(this);

            loadHistoryItems();
        
        // 添加清除全部记录的按钮点击事件
        clearAllButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                // 确认对话框
                new android.app.AlertDialog.Builder(HistoryActivity.this)
                        .setTitle("确认清除")
                        .setMessage("确定要清除所有历史记录吗？")
                        .setPositiveButton("确定", new android.content.DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(android.content.DialogInterface dialog, int which) {
                                // 先获取所有历史记录，删除相关媒体文件
                                List<HistoryItem> allItems = dbHelper.getAllHistoryItems();
                                for (HistoryItem item : allItems) {
                                    deleteMediaFilesForItem(item);
                                }
                                // 然后删除所有历史记录
                                dbHelper.deleteAllHistoryItems();
                                loadHistoryItems();
                                Toast.makeText(HistoryActivity.this, "全部历史记录已清除", Toast.LENGTH_SHORT).show();
                            }
                        })
                        .setNegativeButton("取消", null)
                        .show();
            }
        });

        historyListView.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                try {
                    HistoryItem item = historyItems.get(position);
                    // 启动ResponseActivity显示历史记录的详细内容
                    Intent intent = new Intent(HistoryActivity.this, ResponseActivity.class);
                    intent.putExtra("response", item.getResponse());
                    intent.putExtra("userInput", item.getQuestion());
                    
                    // 解析截图路径
                    String screenshotPath = item.getScreenshotPath();
                    if (screenshotPath != null && !screenshotPath.isEmpty()) {
                        if (screenshotPath.contains(",")) {
                            // 多个截图路径
                            String[] screenshotPaths = screenshotPath.split(",");
                            intent.putExtra("screenshotPaths", screenshotPaths);
                        } else {
                            // 单个截图路径
                            intent.putExtra("screenshotPath", screenshotPath);
                        }
                    }
                    
                    // 传递音频路径
                    String audioPath = item.getAudioPath();
                    if (audioPath != null && !audioPath.isEmpty()) {
                        intent.putExtra("audioPath", audioPath);
                    }
                    
                    startActivity(intent);
                } catch (Exception e) {
                    Log.e("HistoryActivity", "Error in item click", e);
                    Toast.makeText(HistoryActivity.this, "打开历史记录失败", Toast.LENGTH_SHORT).show();
                }
            }
        });

        historyListView.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(AdapterView<?> parent, View view, int position, long id) {
                final HistoryItem item = historyItems.get(position);
                // 确认对话框
                new android.app.AlertDialog.Builder(HistoryActivity.this)
                        .setTitle("确认删除")
                        .setMessage("确定要删除这条历史记录吗？")
                        .setPositiveButton("确定", new android.content.DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(android.content.DialogInterface dialog, int which) {
                                // 先删除相关媒体文件
                                deleteMediaFilesForItem(item);
                                // 然后删除历史记录
                                dbHelper.deleteHistoryItem(item.getId());
                                loadHistoryItems();
                                Toast.makeText(HistoryActivity.this, "历史记录已删除", Toast.LENGTH_SHORT).show();
                            }
                        })
                        .setNegativeButton("取消", null)
                        .show();
                return true;
            }
        });
        } catch (Exception e) {
            Log.e("HistoryActivity", "Error in onCreate", e);
            Toast.makeText(this, "加载历史记录失败", Toast.LENGTH_SHORT).show();
            finish();
        }
    }

    private String getResponseSummary(String response) {
        if (response == null || response.isEmpty()) {
            return "无回答内容";
        }
        
        // 尝试从JSON中提取names字段
        try {
            int jsonStart = response.indexOf('{');
            if (jsonStart != -1) {
                String jsonPart = response.substring(jsonStart);
                org.json.JSONObject rootObject = new org.json.JSONObject(jsonPart);
                if (rootObject.has("names")) {
                    String names = rootObject.getString("names");
                    if (!names.isEmpty()) {
                        return names;
                    }
                }
            }
        } catch (Exception e) {
            // JSON解析失败，使用默认逻辑
            Log.e("HistoryActivity", "Error parsing JSON for summary", e);
        }
        
        // 提取第一行作为摘要
        String[] lines = response.split("\\n");
        String firstLine = lines[0].trim();
        
        // 限制摘要长度为100个字符
        if (firstLine.length() > 100) {
            firstLine = firstLine.substring(0, 100) + "...";
        }
        
        return firstLine;
    }

    private void loadHistoryItems() {
        try {
            historyItems = dbHelper.getAllHistoryItems();
            if (historyItems.isEmpty()) {
                historyListView.setVisibility(View.GONE);
                emptyHistoryTextView.setVisibility(View.VISIBLE);
            } else {
                historyListView.setVisibility(View.VISIBLE);
                emptyHistoryTextView.setVisibility(View.GONE);
                // 使用自定义Adapter
                ArrayAdapter<HistoryItem> adapter = new ArrayAdapter<HistoryItem>(this, R.layout.history_list_item, historyItems) {
                    @Override
                    public View getView(int position, View convertView, ViewGroup parent) {
                        View view;
                        if (convertView == null) {
                            // 从布局文件中加载视图
                            view = getLayoutInflater().inflate(R.layout.history_list_item, parent, false);
                        } else {
                            view = convertView;
                        }

                        try {
                            TextView titleTextView = view.findViewById(R.id.historyItemTitle);
                            TextView timeTextView = view.findViewById(R.id.historyItemTime);
                            ImageView imageView = view.findViewById(R.id.historyItemImage);

                            HistoryItem item = historyItems.get(position);
                            titleTextView.setText(getResponseSummary(item.getResponse()));
                            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
                            timeTextView.setText(sdf.format(new Date(item.getTimestamp())));

                            // 加载第一张图片
                            String screenshotPath = item.getScreenshotPath();
                            if (screenshotPath != null && !screenshotPath.isEmpty()) {
                                try {
                                    String firstImagePath;
                                    if (screenshotPath.contains(",")) {
                                        // 多个截图路径，取第一个
                                        firstImagePath = screenshotPath.split(",")[0];
                                    } else {
                                        // 单个截图路径
                                        firstImagePath = screenshotPath;
                                    }

                                    // 加载图片
                                    File imageFile = new File(firstImagePath);
                                    if (imageFile.exists()) {
                                        try {
                                            Bitmap bitmap = BitmapFactory.decodeFile(firstImagePath);
                                            if (bitmap != null) {
                                                imageView.setImageBitmap(bitmap);
                                            }
                                        } catch (Exception e) {
                                            Log.e("HistoryActivity", "Error decoding bitmap", e);
                                        }
                                    }
                                } catch (Exception e) {
                                    Log.e("HistoryActivity", "Error processing screenshot path", e);
                                }
                            }
                        } catch (Exception e) {
                            Log.e("HistoryActivity", "Error in getView", e);
                        }

                        return view;
                    }
                };
                historyListView.setAdapter(adapter);
            }
        } catch (Exception e) {
            Log.e("HistoryActivity", "Error loading history items", e);
            historyListView.setVisibility(View.GONE);
            emptyHistoryTextView.setVisibility(View.VISIBLE);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadHistoryItems();
    }

    // 删除历史记录相关的媒体文件
    private void deleteMediaFilesForItem(HistoryItem item) {
        // 删除截图文件
        String screenshotPath = item.getScreenshotPath();
        if (screenshotPath != null && !screenshotPath.isEmpty()) {
            String[] paths = screenshotPath.split(",");
            for (String path : paths) {
                if (!path.isEmpty()) {
                    File file = new File(path);
                    if (file.exists()) {
                        if (file.delete()) {
                            Log.d("HistoryActivity", "Deleted screenshot file: " + file.getName());
                        }
                    }
                }
            }
        }
        
        // 删除音频文件
        String audioPath = item.getAudioPath();
        if (audioPath != null && !audioPath.isEmpty()) {
            File file = new File(audioPath);
            if (file.exists()) {
                if (file.delete()) {
                    Log.d("HistoryActivity", "Deleted audio file: " + file.getName());
                }
            }
        }
    }
    
    @Override
    protected void onDestroy() {
        super.onDestroy();
        dbHelper.close();
    }
}