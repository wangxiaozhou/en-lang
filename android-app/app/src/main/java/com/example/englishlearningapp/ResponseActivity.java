package com.example.englishlearningapp;

import androidx.appcompat.app.AppCompatActivity;
import android.os.Bundle;
import android.view.View;
import android.content.Context;
import android.content.Intent;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import android.media.MediaPlayer;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import androidx.viewpager.widget.ViewPager;
import io.noties.markwon.Markwon;

public class ResponseActivity extends AppCompatActivity {

    private TextView userInputTextView;
    private ImageView screenshotImageView;
    private LinearLayout screenshotsLayout;
    private Button playAudioButton;
    private TextToSpeechService ttsService;
    private VoiceServiceFactory.VoiceService voiceService;
    private MediaPlayer mediaPlayer;
    private ResponseProcessor.EnglishLearningContent content;
    private String audioPath;
    private ImageView previewImageView;
    private ViewPager viewPager;
    private ArrayList<String> allScreenshotPaths;
    private android.widget.ImageButton floatingSpeakButton;
    // 语音缓存
    private java.util.HashMap<String, String> voiceCache;
    private File voiceCacheDir;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_response);

        userInputTextView = findViewById(R.id.userInputTextView);
        screenshotImageView = findViewById(R.id.screenshotImageView);
        screenshotsLayout = findViewById(R.id.screenshotsLayout);
        playAudioButton = findViewById(R.id.playAudioButton);

        ttsService = new TextToSpeechService(this);
        // 初始化语音服务
        voiceService = VoiceServiceFactory.createVoiceService(this);
        voiceService.init();
        mediaPlayer = new MediaPlayer();
        
        // 初始化语音缓存
        initVoiceCache();
        
        // 请求权限
        requestPermissions();
        
        // 初始化预览ImageView
        previewImageView = new ImageView(this);
        previewImageView.setLayoutParams(new android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT
        ));
        previewImageView.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        previewImageView.setBackgroundColor(0xFF000000); // 黑色背景
        previewImageView.setVisibility(View.GONE);
        
        // 初始化ViewPager用于滑动切换图片
        viewPager = new ViewPager(this);
        viewPager.setLayoutParams(new android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT
        ));
        viewPager.setVisibility(View.GONE);
        
        // 添加预览ImageView和ViewPager到布局
        android.widget.FrameLayout.LayoutParams params = new android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT
        );
        android.widget.FrameLayout contentLayout = (android.widget.FrameLayout) findViewById(android.R.id.content);
        contentLayout.addView(previewImageView, params);
        contentLayout.addView(viewPager, params);
        
        // 创建悬浮球按钮
        floatingSpeakButton = new android.widget.ImageButton(this);
        android.widget.FrameLayout.LayoutParams floatingParams = new android.widget.FrameLayout.LayoutParams(
                250, // 宽度 (3倍以上)
                250, // 高度 (3倍以上)
                android.widget.FrameLayout.LayoutParams.WRAP_CONTENT
        );
        floatingParams.gravity = android.view.Gravity.CENTER | android.view.Gravity.RIGHT;
        floatingParams.setMargins(0, 0, 24, 0);
        floatingSpeakButton.setLayoutParams(floatingParams);
        
        // 美化悬浮球
        floatingSpeakButton.setBackgroundResource(R.drawable.floating_button_background);
        floatingSpeakButton.setImageResource(android.R.drawable.ic_btn_speak_now);
        floatingSpeakButton.setScaleType(android.widget.ImageView.ScaleType.CENTER);
        floatingSpeakButton.setPadding(40, 40, 40, 40);
        floatingSpeakButton.setElevation(16f);
        floatingSpeakButton.setClickable(true);
        floatingSpeakButton.setLongClickable(true);
        
        // 添加触摸监听器，实现拖动功能
        floatingSpeakButton.setOnTouchListener(new android.view.View.OnTouchListener() {
            private int lastAction;
            private int initialX;
            private int initialY;
            private float initialTouchX;
            private float initialTouchY;
            
            @Override
            public boolean onTouch(android.view.View v, android.view.MotionEvent event) {
                switch (event.getAction()) {
                    case android.view.MotionEvent.ACTION_DOWN:
                        // 记录初始位置
                        initialX = (int) v.getX();
                        initialY = (int) v.getY();
                        initialTouchX = event.getRawX();
                        initialTouchY = event.getRawY();
                        lastAction = android.view.MotionEvent.ACTION_DOWN;
                        return true;
                    
                    case android.view.MotionEvent.ACTION_MOVE:
                        // 计算移动距离
                        float currentX = event.getRawX();
                        float currentY = event.getRawY();
                        int offsetX = (int) (currentX - initialTouchX);
                        int offsetY = (int) (currentY - initialTouchY);
                        
                        // 更新悬浮球位置
                        v.setX(initialX + offsetX);
                        v.setY(initialY + offsetY);
                        
                        lastAction = android.view.MotionEvent.ACTION_MOVE;
                        return true;
                    
                    case android.view.MotionEvent.ACTION_UP:
                        // 如果是点击事件
                        if (lastAction == android.view.MotionEvent.ACTION_DOWN) {
                            // 处理点击事件
                            if (content != null) {
                                // 检查权限并尝试朗读
                                if (checkPermissions()) {
                                    try {
                                        // 首先尝试朗读主要响应
                                        if (!content.mainResponse.isEmpty()) {
                                            // 检查是否有缓存的语音
                                            String cachedVoicePath = getCachedVoice(content.mainResponse);
                                            if (cachedVoicePath != null) {
                                                // 使用缓存的语音文件
                                                playCachedVoice(cachedVoicePath);
                                                android.widget.Toast.makeText(ResponseActivity.this, "正在播放缓存的语音", android.widget.Toast.LENGTH_SHORT).show();
                                            } else {
                                                // 使用语音服务进行语音朗读
                                                voiceService.speak(content.mainResponse);
                                                android.widget.Toast.makeText(ResponseActivity.this, "正在朗读识别结果", android.widget.Toast.LENGTH_SHORT).show();
                                            }
                                        } else if (!content.itemsList.isEmpty()) {
                                            // 如果没有主要响应，朗读第一个物品的名称
                                            ResponseProcessor.ItemContent firstItem = content.itemsList.get(0);
                                            String textToSpeak = firstItem.enName + " (" + firstItem.cnName + ")";
                                            // 检查是否有缓存的语音
                                            String cachedVoicePath = getCachedVoice(textToSpeak);
                                            if (cachedVoicePath != null) {
                                                // 使用缓存的语音文件
                                                playCachedVoice(cachedVoicePath);
                                                android.widget.Toast.makeText(ResponseActivity.this, "正在播放缓存的语音", android.widget.Toast.LENGTH_SHORT).show();
                                            } else {
                                                // 使用语音服务进行语音朗读
                                                voiceService.speak(textToSpeak);
                                                android.widget.Toast.makeText(ResponseActivity.this, "正在朗读物品名称", android.widget.Toast.LENGTH_SHORT).show();
                                            }
                                        } else {
                                            android.widget.Toast.makeText(ResponseActivity.this, "没有可朗读的内容", android.widget.Toast.LENGTH_SHORT).show();
                                        }
                                    } catch (Exception e) {
                                        android.widget.Toast.makeText(ResponseActivity.this, "语音朗读失败: " + e.getMessage(), android.widget.Toast.LENGTH_SHORT).show();
                                    }
                                } else {
                                    android.widget.Toast.makeText(ResponseActivity.this, "缺少必要权限，请在设置中允许应用使用音频", android.widget.Toast.LENGTH_LONG).show();
                                }
                            } else {
                                android.widget.Toast.makeText(ResponseActivity.this, "内容未加载完成", android.widget.Toast.LENGTH_SHORT).show();
                            }
                        }
                        return true;
                    
                    default:
                        return false;
                }
            }
        });
        
        contentLayout.addView(floatingSpeakButton);

        // 获取从MainActivity传递的响应数据和用户输入
        String response = getIntent().getStringExtra("response");
        String userInput = getIntent().getStringExtra("userInput");
        String[] screenshotPaths = getIntent().getStringArrayExtra("screenshotPaths");
        String screenshotPath = getIntent().getStringExtra("screenshotPath");
        audioPath = getIntent().getStringExtra("audioPath");
        
        // 显示用户输入
        if (userInput != null) {
            userInputTextView.setText(userInput);
            // 添加长按复制功能
            addCopyFunctionality(userInputTextView);
        }
        
        // 初始化截图路径列表
        allScreenshotPaths = new ArrayList<>();
        
        // 显示多个截图
        if (screenshotPaths != null && screenshotPaths.length > 0) {
            // 隐藏单个截图的ImageView
            screenshotImageView.setVisibility(View.GONE);
            // 修改screenshotsLayout为水平方向，设置为可滚动
            screenshotsLayout.setOrientation(LinearLayout.HORIZONTAL);
            screenshotsLayout.setHorizontalScrollBarEnabled(true);
            screenshotsLayout.setScrollbarFadingEnabled(false);
            // 显示所有截图
            for (String path : screenshotPaths) {
                File screenshotFile = new File(path);
                if (screenshotFile.exists()) {
                    allScreenshotPaths.add(path);
                    ImageView imageView = new ImageView(this);
                    imageView.setLayoutParams(new LinearLayout.LayoutParams(
                            200,
                            200
                    ));
                    imageView.setScaleType(ImageView.ScaleType.CENTER_CROP);
                    imageView.setAdjustViewBounds(true);
                    imageView.setPadding(10, 0, 10, 0);
                    imageView.setClickable(true);
                    
                    // 添加点击放大功能
                    final int position = allScreenshotPaths.size() - 1;
                    imageView.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            // 在当前页打开预览，使用ViewPager实现滑动切换
                            if (!allScreenshotPaths.isEmpty()) {
                                viewPager.setAdapter(new ScreenshotPagerAdapter(allScreenshotPaths));
                                viewPager.setCurrentItem(position);
                                viewPager.setVisibility(View.VISIBLE);
                            }
                        }
                    });
                    
                    Bitmap bitmap = BitmapFactory.decodeFile(path);
                    imageView.setImageBitmap(bitmap);
                    screenshotsLayout.addView(imageView);
                }
            }
        } else if (screenshotPath != null) {
            // 显示单个截图
            File screenshotFile = new File(screenshotPath);
            if (screenshotFile.exists()) {
                allScreenshotPaths.add(screenshotPath);
                Bitmap bitmap = BitmapFactory.decodeFile(screenshotPath);
                screenshotImageView.setImageBitmap(bitmap);
                
                // 添加点击放大功能
                screenshotImageView.setClickable(true);
                screenshotImageView.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        // 在当前页打开预览，使用ViewPager实现滑动切换
                        if (!allScreenshotPaths.isEmpty()) {
                            viewPager.setAdapter(new ScreenshotPagerAdapter(allScreenshotPaths));
                            viewPager.setCurrentItem(0);
                            viewPager.setVisibility(View.VISIBLE);
                        }
                    }
                });
            }
        }
        
        // 处理音频播放按钮
        if (audioPath != null) {
            File audioFile = new File(audioPath);
            if (audioFile.exists()) {
                playAudioButton.setVisibility(View.VISIBLE);
            }
        }
        
        if (response != null) {
            try {
                content = ResponseProcessor.processResponse(response);
                displayContent(content);
            } catch (Exception e) {
                // 显示原始响应内容，确保页面不会崩溃
                LinearLayout itemsContainer = findViewById(R.id.itemsContainer);
                itemsContainer.removeAllViews();
                
                TextView errorTextView = new TextView(this);
                errorTextView.setLayoutParams(new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                ));
                errorTextView.setText(response);
                errorTextView.setTextSize(16);
                itemsContainer.addView(errorTextView);
                
                // 弹给用户异常信息
                Toast.makeText(this, "解析响应内容时出错: " + e.getMessage(), Toast.LENGTH_LONG).show();
                e.printStackTrace();
            }
        }


        
        playAudioButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                playAudio();
            }
        });
    }

    private void displayContent(ResponseProcessor.EnglishLearningContent content) {
        // 清除之前的内容
        LinearLayout itemsContainer = findViewById(R.id.itemsContainer);
        itemsContainer.removeAllViews();
        
        // 显示主要响应（names）
        if (!content.mainResponse.isEmpty()) {
            // 创建names块
            LinearLayout namesBlock = new LinearLayout(this);
            LinearLayout.LayoutParams namesLayoutParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
            );
            namesLayoutParams.setMargins(0, 0, 0, 24);
            namesBlock.setLayoutParams(namesLayoutParams);
            namesBlock.setOrientation(LinearLayout.VERTICAL);
            namesBlock.setBackgroundResource(R.drawable.item_block_background);
            namesBlock.setPadding(20, 20, 20, 20);
            
            // 显示标题
            TextView namesTitleTextView = new TextView(this);
            namesTitleTextView.setLayoutParams(new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
            ));
            namesTitleTextView.setText("🔍 识别结果");
            namesTitleTextView.setTextSize(16);
            namesTitleTextView.setTypeface(null, android.graphics.Typeface.BOLD);
            namesTitleTextView.setTextColor(getResources().getColor(R.color.colorAccent));
            namesTitleTextView.setPadding(0, 0, 0, 10);
            namesBlock.addView(namesTitleTextView);
            
            // 显示内容
            TextView namesContentTextView = new TextView(this);
            namesContentTextView.setLayoutParams(new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
            ));
            namesContentTextView.setText(content.mainResponse);
            namesContentTextView.setTextSize(14);
            namesContentTextView.setLineSpacing(0, 1.2f);
            namesContentTextView.setPadding(16, 0, 0, 16);
            addCopyFunctionality(namesContentTextView);
            namesBlock.addView(namesContentTextView);
            
            itemsContainer.addView(namesBlock);
        }
        
        // 显示每个物品
        Markwon markwon = Markwon.create(this);
        for (int i = 0; i < content.itemsList.size(); i++) {
            ResponseProcessor.ItemContent item = content.itemsList.get(i);
            // 创建物品块
            LinearLayout itemBlock = new LinearLayout(this);
            LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
            );
            layoutParams.setMargins(0, 0, 0, 24);
            itemBlock.setLayoutParams(layoutParams);
            itemBlock.setOrientation(LinearLayout.VERTICAL);
            itemBlock.setBackgroundResource(R.drawable.item_block_background);
            itemBlock.setPadding(20, 20, 20, 20);
            
            // 显示物品序号和名称
            TextView itemNameTextView = new TextView(this);
            itemNameTextView.setLayoutParams(new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
            ));
            itemNameTextView.setText("物品 " + (i + 1) + ": " + item.enName + " (" + item.cnName + ")");
            itemNameTextView.setTextSize(18);
            itemNameTextView.setTypeface(null, android.graphics.Typeface.BOLD);
            itemNameTextView.setTextColor(getResources().getColor(R.color.colorPrimary));
            itemNameTextView.setPadding(0, 0, 0, 16);
            itemBlock.addView(itemNameTextView);
            
            // 显示词汇学习
            if (!item.vocabularyLearning.isEmpty()) {
                TextView vocabTitleTextView = new TextView(this);
                vocabTitleTextView.setLayoutParams(new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                ));
                vocabTitleTextView.setText("📚 词汇学习");
                vocabTitleTextView.setTextSize(16);
                vocabTitleTextView.setTypeface(null, android.graphics.Typeface.BOLD);
                vocabTitleTextView.setTextColor(getResources().getColor(R.color.colorAccent));
                vocabTitleTextView.setPadding(0, 0, 0, 10);
                itemBlock.addView(vocabTitleTextView);
                
                TextView vocabTextView = new TextView(this);
                vocabTextView.setLayoutParams(new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                ));
                vocabTextView.setText(item.vocabularyLearning);
                vocabTextView.setTextSize(14);
                vocabTextView.setLineSpacing(0, 1.2f);
                vocabTextView.setPadding(16, 0, 0, 16);
                addCopyFunctionality(vocabTextView);
                itemBlock.addView(vocabTextView);
            }
            
            // 显示语法解释
            if (!item.grammarExplanation.isEmpty()) {
                TextView grammarTitleTextView = new TextView(this);
                grammarTitleTextView.setLayoutParams(new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                ));
                grammarTitleTextView.setText("📝 语法解释");
                grammarTitleTextView.setTextSize(16);
                grammarTitleTextView.setTypeface(null, android.graphics.Typeface.BOLD);
                grammarTitleTextView.setTextColor(getResources().getColor(R.color.colorAccent));
                grammarTitleTextView.setPadding(0, 0, 0, 10);
                itemBlock.addView(grammarTitleTextView);
                
                TextView grammarTextView = new TextView(this);
                grammarTextView.setLayoutParams(new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                ));
                markwon.setMarkdown(grammarTextView, item.grammarExplanation);
                grammarTextView.setTextSize(14);
                grammarTextView.setLineSpacing(0, 1.2f);
                grammarTextView.setPadding(16, 0, 0, 16);
                addCopyFunctionality(grammarTextView);
                itemBlock.addView(grammarTextView);
            }
            
            // 显示语境对话
            if (!item.contextDialogue.isEmpty()) {
                TextView dialogueTitleTextView = new TextView(this);
                dialogueTitleTextView.setLayoutParams(new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                ));
                dialogueTitleTextView.setText("💬 语境对话");
                dialogueTitleTextView.setTextSize(16);
                dialogueTitleTextView.setTypeface(null, android.graphics.Typeface.BOLD);
                dialogueTitleTextView.setTextColor(getResources().getColor(R.color.colorAccent));
                dialogueTitleTextView.setPadding(0, 0, 0, 10);
                itemBlock.addView(dialogueTitleTextView);
                
                TextView dialogueTextView = new TextView(this);
                dialogueTextView.setLayoutParams(new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                ));
                markwon.setMarkdown(dialogueTextView, item.contextDialogue);
                dialogueTextView.setTextSize(14);
                dialogueTextView.setLineSpacing(0, 1.2f);
                dialogueTextView.setPadding(16, 0, 0, 16);
                addCopyFunctionality(dialogueTextView);
                itemBlock.addView(dialogueTextView);
            }
            
            // 添加物品块到容器
            itemsContainer.addView(itemBlock);
        }
    }
    
    private void addCopyFunctionality(TextView textView) {
        // 启用文本选择功能
        textView.setTextIsSelectable(true);
        textView.setFocusable(true);
        textView.setFocusableInTouchMode(true);
    }
    
    private void playAudio() {
        if (audioPath != null) {
            try {
                mediaPlayer.reset();
                mediaPlayer.setDataSource(audioPath);
                mediaPlayer.prepare();
                mediaPlayer.start();
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (ttsService != null) {
            ttsService.shutdown();
        }
        if (voiceService != null) {
            voiceService.release();
        }
        if (mediaPlayer != null) {
            mediaPlayer.release();
        }
    }

    // PagerAdapter for ViewPager
    private class ScreenshotPagerAdapter extends androidx.viewpager.widget.PagerAdapter {
        private ArrayList<String> screenshotPaths;

        public ScreenshotPagerAdapter(ArrayList<String> screenshotPaths) {
            this.screenshotPaths = screenshotPaths;
        }

        @Override
        public int getCount() {
            return screenshotPaths.size();
        }

        @Override
        public boolean isViewFromObject(View view, Object object) {
            return view == object;
        }

        @Override
        public Object instantiateItem(View container, int position) {
            ImageView imageView = new ImageView(ResponseActivity.this);
            imageView.setLayoutParams(new ViewPager.LayoutParams());
            imageView.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
            imageView.setBackgroundColor(0xFF000000); // 黑色背景

            String path = screenshotPaths.get(position);
            Bitmap bitmap = BitmapFactory.decodeFile(path);
            if (bitmap != null) {
                imageView.setImageBitmap(bitmap);
            }

            // 点击图片关闭预览
            imageView.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    previewImageView.setVisibility(View.GONE);
                    viewPager.setVisibility(View.GONE);
                }
            });

            ((ViewPager) container).addView(imageView, 0);
            return imageView;
        }

        @Override
        public void destroyItem(View container, int position, Object object) {
            ((ViewPager) container).removeView((View) object);
        }
    }
    
    private void requestPermissions() {
        String[] permissions = {
            android.Manifest.permission.MODIFY_AUDIO_SETTINGS
        };
        
        // 检查并请求权限
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
            requestPermissions(permissions, 1001);
        }
    }
    
    // 初始化语音缓存
    private void initVoiceCache() {
        // 初始化缓存对象
        voiceCache = new java.util.HashMap<>();
        
        // 创建缓存目录
        voiceCacheDir = new File(getCacheDir(), "voice_cache");
        if (!voiceCacheDir.exists()) {
            voiceCacheDir.mkdirs();
        }
        
        // 加载已有的缓存文件
        loadVoiceCache();
    }
    
    // 加载已有的缓存文件
    private void loadVoiceCache() {
        if (voiceCacheDir.exists() && voiceCacheDir.isDirectory()) {
            File[] files = voiceCacheDir.listFiles();
            if (files != null) {
                for (File file : files) {
                    if (file.isFile() && file.getName().endsWith(".pcm")) {
                        // 文件名格式：md5(text).pcm
                        String fileName = file.getName();
                        String textHash = fileName.substring(0, fileName.lastIndexOf("."));
                        voiceCache.put(textHash, file.getAbsolutePath());
                    }
                }
            }
        }
    }
    
    // 生成文本的MD5哈希值，用于作为缓存键
    private String generateTextHash(String text) {
        try {
            java.security.MessageDigest digest = java.security.MessageDigest.getInstance("MD5");
            byte[] hash = digest.digest(text.getBytes());
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (Exception e) {
            return String.valueOf(text.hashCode());
        }
    }
    
    // 检查语音是否已缓存
    private String getCachedVoice(String text) {
        String textHash = generateTextHash(text);
        
        // 首先检查内存缓存
        String voicePath = voiceCache.get(textHash);
        if (voicePath != null) {
            File cacheFile = new File(voicePath);
            if (cacheFile.exists()) {
                return voicePath;
            } else {
                // 缓存文件不存在，从内存缓存中移除
                voiceCache.remove(textHash);
            }
        }
        
        // 检查缓存目录中是否有对应的缓存文件
        File cacheFile = new File(voiceCacheDir, textHash + ".pcm");
        if (cacheFile.exists()) {
            // 将新发现的缓存文件添加到内存缓存
            voicePath = cacheFile.getAbsolutePath();
            voiceCache.put(textHash, voicePath);
            return voicePath;
        }
        
        return null;
    }
    
    // 缓存语音
    private void cacheVoice(String text, String voicePath) {
        String textHash = generateTextHash(text);
        voiceCache.put(textHash, voicePath);
    }
    
    // 播放缓存的语音文件
    private void playCachedVoice(String voicePath) {
        try {
            // 检查缓存文件是否存在
            File cacheFile = new File(voicePath);
            if (!cacheFile.exists()) {
                android.widget.Toast.makeText(this, "缓存文件不存在: " + voicePath, android.widget.Toast.LENGTH_SHORT).show();
                return;
            }
            
            // 使用AudioTrack播放PCM格式的音频文件
            int sampleRate = 16000; // 16kHz
            int channelConfig = android.media.AudioFormat.CHANNEL_OUT_MONO;
            int audioFormat = android.media.AudioFormat.ENCODING_PCM_16BIT;
            int bufferSize = android.media.AudioTrack.getMinBufferSize(sampleRate, channelConfig, audioFormat);
            
            android.media.AudioTrack audioTrack = new android.media.AudioTrack(
                    android.media.AudioManager.STREAM_MUSIC,
                    sampleRate,
                    channelConfig,
                    audioFormat,
                    bufferSize * 2,
                    android.media.AudioTrack.MODE_STREAM
            );
            
            // 读取音频数据
            java.io.FileInputStream fis = new java.io.FileInputStream(cacheFile);
            byte[] buffer = new byte[4096];
            int read;
            
            // 开始播放
            audioTrack.play();
            
            // 写入音频数据
            while ((read = fis.read(buffer)) != -1) {
                audioTrack.write(buffer, 0, read);
            }
            
            // 关闭流和释放资源
            fis.close();
            audioTrack.stop();
            audioTrack.release();
            
        } catch (Exception e) {
            e.printStackTrace();
            android.widget.Toast.makeText(this, "播放缓存语音失败: " + e.getMessage(), android.widget.Toast.LENGTH_SHORT).show();
        }
    }
    
    private boolean checkPermissions() {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
            return checkSelfPermission(android.Manifest.permission.MODIFY_AUDIO_SETTINGS) == android.content.pm.PackageManager.PERMISSION_GRANTED;
        }
        return true;
    }
}