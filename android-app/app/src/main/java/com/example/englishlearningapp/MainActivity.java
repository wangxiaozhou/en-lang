package com.example.englishlearningapp;

import androidx.appcompat.app.AppCompatActivity;
import androidx.camera.view.PreviewView;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.video.Recorder;
import androidx.camera.video.Recording;
import androidx.camera.video.VideoCapture;
import androidx.camera.video.VideoRecordEvent;
import androidx.camera.video.FileOutputOptions;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.preference.PreferenceManager;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.util.Log;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;
import com.google.common.util.concurrent.ListenableFuture;
import java.io.File;
import java.util.ArrayList;
import java.util.Locale;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.Timer;
import java.util.TimerTask;

public class MainActivity extends AppCompatActivity {

    private static final int REQUEST_CAMERA_PERMISSION = 100;
    private PreviewView previewView;
    private Button askButton;
    private Button voiceButton;
    private Button historyButton;
    private Button settingsButton;
    private EditText questionEditText;
    private ListenableFuture<ProcessCameraProvider> cameraProviderFuture;
    private VideoCapture<Recorder> videoCapture;
    private Recording recording;
    private androidx.camera.core.ImageCapture imageCapture;
    private ExecutorService cameraExecutor;
    private Handler screenshotHandler;
    private int screenshotCount = 0;
    private int MAX_SCREENSHOTS = 5; // 默认值，会从设置中加载
    private long SCREENSHOT_INTERVAL = 300; // 默认值，会从设置中加载
    private int SCREENSHOT_DURATION = 5; // 默认值，会从设置中加载
    private SpeechRecognizer speechRecognizer;
    private Intent speechRecognizerIntent;
    private File currentAudioFile;
    private File lastScreenshotFile;
    private ArrayList<File> screenshotFiles;
    private VoiceServiceFactory.VoiceService voiceService;
    private AudioRecorder audioRecorder;
    private long voiceButtonPressTime = 0; // 记录按下按钮的时间

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        previewView = findViewById(R.id.previewView);
        askButton = findViewById(R.id.askButton);
        voiceButton = findViewById(R.id.voiceButton);
        historyButton = findViewById(R.id.historyButton);
        settingsButton = findViewById(R.id.settingsButton);
        // 移除文本输入框
        askButton.setText("识别");
        cameraProviderFuture = ProcessCameraProvider.getInstance(this);
        cameraExecutor = Executors.newSingleThreadExecutor();
        screenshotHandler = new Handler(Looper.getMainLooper());

        // 初始化语音服务
        voiceService = VoiceServiceFactory.createVoiceService(this);
        voiceService.init();

        // 初始化音频录制器
        audioRecorder = new AudioRecorder(this);

        // 初始化语音识别
        initSpeechRecognizer();

        // 加载用户配置的截图参数
        loadScreenshotSettings();

        settingsButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, SettingsActivity.class));
            }
        });

        historyButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, HistoryActivity.class));
            }
        });

        askButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                // 清除之前的截图文件，确保使用新的截图
                screenshotFiles = new ArrayList<>();
                lastScreenshotFile = null;
                
                // 开始截图，截图完成后再处理问题
                captureScreenshots(() -> {
                    processQuestion("识别图片中的内容");
                });
            }
        });

        voiceButton.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                switch (event.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        // 记录按下按钮的时间
                        voiceButtonPressTime = System.currentTimeMillis();
                        // 按下按钮开始录音
                        startVoiceRecording();
                        break;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        // 计算按下的时间
                        long pressDuration = System.currentTimeMillis() - voiceButtonPressTime;
                        if (pressDuration < 500) {
                            // 按下时间太短，阻断流程
                            if (audioRecorder != null && audioRecorder.isRecording()) {
                                audioRecorder.stopRecording();
                            }
                            Toast.makeText(MainActivity.this, "说话时间太短", Toast.LENGTH_SHORT).show();
                        } else {
                            // 松开按钮停止录音
                            stopVoiceRecording();
                        }
                        break;
                }
                return true;
            }
        });

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO, Manifest.permission.WRITE_EXTERNAL_STORAGE}, REQUEST_CAMERA_PERMISSION);
        } else {
            startCamera();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_CAMERA_PERMISSION) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                startCamera();
            }
        }
    }

    private void startCamera() {
        cameraProviderFuture.addListener(() -> {
            try {
                ProcessCameraProvider cameraProvider = cameraProviderFuture.get();
                bindPreview(cameraProvider);
            } catch (ExecutionException | InterruptedException e) {
                Log.e("MainActivity", "Error starting camera", e);
            }
        }, ContextCompat.getMainExecutor(this));
    }

    private void bindPreview(ProcessCameraProvider cameraProvider) {
        Preview preview = new Preview.Builder().build();
        CameraSelector cameraSelector = new CameraSelector.Builder()
                .requireLensFacing(CameraSelector.LENS_FACING_BACK)
                .build();

        Recorder recorder = new Recorder.Builder().build();
        videoCapture = VideoCapture.withOutput(recorder);

        // 添加ImageCapture来获取截图
        imageCapture = new androidx.camera.core.ImageCapture.Builder()
                .setTargetResolution(new android.util.Size(1280, 720))
                .build();

        preview.setSurfaceProvider(previewView.getSurfaceProvider());
        cameraProvider.bindToLifecycle(this, cameraSelector, preview, videoCapture, imageCapture);
    }

    private void startRecording() {
        if (videoCapture == null) {
            return;
        }

        // 创建音频文件
        currentAudioFile = new File(getExternalFilesDir(Environment.DIRECTORY_MUSIC),
                "audio_" + System.currentTimeMillis() + ".mp4");

        // 简化录制逻辑，使用正确的CameraX 1.3.0 API
        try {
            // 创建FileOutputOptions
            androidx.camera.video.FileOutputOptions outputOptions = new androidx.camera.video.FileOutputOptions.Builder(currentAudioFile).build();
            
            // 准备并开始录制
            videoCapture.getOutput().prepareRecording(this, outputOptions)
                    .withAudioEnabled()
                    .start(cameraExecutor, event -> {
                        // 处理视频录制事件
                        if (event instanceof androidx.camera.video.VideoRecordEvent.Start) {
                            runOnUiThread(() -> {
                                Toast.makeText(MainActivity.this, "录制开始", Toast.LENGTH_SHORT).show();
                            });
                        } else if (event instanceof androidx.camera.video.VideoRecordEvent.Finalize) {
                            runOnUiThread(() -> {
                                Toast.makeText(MainActivity.this, "录制结束", Toast.LENGTH_SHORT).show();
                            });
                        }
                    });
        } catch (Exception e) {
            Log.e("MainActivity", "Error starting recording", e);
            runOnUiThread(() -> {
                Toast.makeText(MainActivity.this, "录制失败: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            });
        }
    }

    private void captureScreenshots() {
        captureScreenshots(null);
    }

    private void captureScreenshots(Runnable callback) {
        // 初始化截图文件列表
        screenshotFiles = new ArrayList<>();
        
        // 计算实际需要的截图数量
        int actualScreenshots = MAX_SCREENSHOTS;
        
        // 使用CountDownLatch来等待所有截图任务完成
        final java.util.concurrent.CountDownLatch latch = new java.util.concurrent.CountDownLatch(actualScreenshots);
        
        // 并行执行所有截图任务，提高响应速度
        for (int i = 0; i < actualScreenshots; i++) {
            final int index = i;
            // 延迟执行每个截图任务，以获取不同时间点的截图
            screenshotHandler.postDelayed(new Runnable() {
                @Override
                public void run() {
                    // 在后台线程中执行截图
                    new Thread(new Runnable() {
                        @Override
                        public void run() {
                            File screenshotFile = captureSingleScreenshot();
                            if (screenshotFile != null) {
                                synchronized (screenshotFiles) {
                                    screenshotFiles.add(screenshotFile);
                                    lastScreenshotFile = screenshotFile;
                                }
                            }
                            latch.countDown();
                        }
                    }).start();
                }
            }, i * SCREENSHOT_INTERVAL);
        }
        
        // 等待所有截图任务完成
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    // 等待所有截图任务完成，最多等待5秒
                    latch.await(5, java.util.concurrent.TimeUnit.SECONDS);
                } catch (InterruptedException e) {
                    Log.e("MainActivity", "Error waiting for screenshots", e);
                }
                
                // 截图完成后调用回调
                runOnUiThread(() -> {
                    Toast.makeText(MainActivity.this, "截图完成，共" + screenshotFiles.size() + "张", Toast.LENGTH_SHORT).show();
                    if (callback != null) {
                        callback.run();
                    }
                });
            }
        }).start();
    }

    private File captureSingleScreenshot() {
        // 实现单个截图的逻辑
        final File[] screenshotFile = new File[1];
        final java.util.concurrent.CountDownLatch latch = new java.util.concurrent.CountDownLatch(1);
        
        try {
            // 创建截图文件
            screenshotFile[0] = new File(getExternalFilesDir(Environment.DIRECTORY_PICTURES),
                    "screenshot_" + System.currentTimeMillis() + ".jpg");
            
            // 使用ImageCapture来获取截图
            if (imageCapture != null) {
                androidx.camera.core.ImageCapture.OutputFileOptions outputFileOptions = new androidx.camera.core.ImageCapture.OutputFileOptions.Builder(screenshotFile[0]).build();
                imageCapture.takePicture(outputFileOptions, cameraExecutor, new androidx.camera.core.ImageCapture.OnImageSavedCallback() {
                    @Override
                    public void onImageSaved(@androidx.annotation.NonNull androidx.camera.core.ImageCapture.OutputFileResults outputFileResults) {
                        // 截图成功
                        latch.countDown();
                    }
                    
                    @Override
                    public void onError(@androidx.annotation.NonNull androidx.camera.core.ImageCaptureException exception) {
                        // 截图失败
                        screenshotFile[0] = null;
                        latch.countDown();
                    }
                });
                
                // 增加等待时间，确保截图完成
                latch.await(1000, java.util.concurrent.TimeUnit.MILLISECONDS);
                
                // 检查文件是否存在且不为空
                if (screenshotFile[0] != null && (!screenshotFile[0].exists() || screenshotFile[0].length() == 0)) {
                    screenshotFile[0] = null;
                }
            }
        } catch (Exception e) {
            // 发生异常，返回null
            screenshotFile[0] = null;
        }
        return screenshotFile[0];
    }

    private void loadScreenshotSettings() {
        android.preference.PreferenceManager.setDefaultValues(this, R.xml.preferences, false);
        SharedPreferences preferences = PreferenceManager.getDefaultSharedPreferences(this);
        try {
            // 尝试使用getInt获取整数值
            SCREENSHOT_INTERVAL = preferences.getInt("screenshot_interval", 500);
            SCREENSHOT_DURATION = preferences.getInt("screenshot_duration", 5);
            int maxScreenshotsSetting = preferences.getInt("max_screenshots", 15);
            
            // 根据截图时长和间隔计算实际需要的截图数量
            // 计算公式：截图数量 = 截图时长(秒) * 1000 / 截图间隔(毫秒)
            int calculatedScreenshots = (SCREENSHOT_DURATION * 1000) / (int) SCREENSHOT_INTERVAL;
            
            // 确保截图数量不超过最大限制
            MAX_SCREENSHOTS = Math.min(calculatedScreenshots, maxScreenshotsSetting);
            
            // 确保至少有1张截图
            MAX_SCREENSHOTS = Math.max(1, MAX_SCREENSHOTS);
        } catch (ClassCastException e) {
            // 如果类型转换失败，尝试使用getString
            try {
                String intervalStr = preferences.getString("screenshot_interval", "500");
                SCREENSHOT_INTERVAL = Integer.parseInt(intervalStr);
                String durationStr = preferences.getString("screenshot_duration", "5");
                SCREENSHOT_DURATION = Integer.parseInt(durationStr);
                String maxScreenshotsStr = preferences.getString("max_screenshots", "15");
                int maxScreenshotsSetting = Integer.parseInt(maxScreenshotsStr);
                
                // 根据截图时长和间隔计算实际需要的截图数量
                // 计算公式：截图数量 = 截图时长(秒) * 1000 / 截图间隔(毫秒)
                int calculatedScreenshots = (SCREENSHOT_DURATION * 1000) / (int) SCREENSHOT_INTERVAL;
                
                // 确保截图数量不超过最大限制
                MAX_SCREENSHOTS = Math.min(calculatedScreenshots, maxScreenshotsSetting);
                
                // 确保至少有1张截图
                MAX_SCREENSHOTS = Math.max(1, MAX_SCREENSHOTS);
            } catch (Exception ex) {
                // 如果仍然失败，使用默认值
                SCREENSHOT_INTERVAL = 500;
                SCREENSHOT_DURATION = 5;
                MAX_SCREENSHOTS = 5;
            }
        } catch (Exception e) {
            // 如果其他错误，使用默认值
            SCREENSHOT_INTERVAL = 500;
            SCREENSHOT_DURATION = 5;
            MAX_SCREENSHOTS = 5;
        }
    }

    private void processQuestion(String question) {
        processQuestion(question, null);
    }

    private void processQuestion(String question, File audioFile) {
        // 检查网络连接
        if (!isNetworkConnected()) {
            Toast.makeText(this, "网络连接失败，请检查网络设置", Toast.LENGTH_SHORT).show();
            return;
        }

        // 加载LLM API配置
        SharedPreferences preferences = PreferenceManager.getDefaultSharedPreferences(this);
        String apiTypeStr = preferences.getString("api_type", "openai");
        String apiKey = preferences.getString("api_key", "");
        String modelName = preferences.getString("model_name", "gpt-4o");
        String apiUrl = preferences.getString("api_url", "https://api.openai.com/v1/chat/completions");
        String systemPrompt = preferences.getString("system_prompt", "【测试系统提示词】你是一个英语学习助手，根据用户提交的图片，识别所有能识别的物品实体，使用简洁回答，包含中文和对应的英文单词，以及英文单词的常用场景。");
        Log.d("MainActivity", "Loaded system prompt: " + systemPrompt);

        // 检查API Key是否配置
        if (apiKey.isEmpty()) {
            Toast.makeText(this, "请在设置中配置API Key", Toast.LENGTH_SHORT).show();
            return;
        }

        LLMService.API_TYPE apiType = apiTypeStr.equals("openai") ? LLMService.API_TYPE.OPENAI : LLMService.API_TYPE.ANTHROPIC;

        // 创建LLMService实例
        LLMService llmService = new LLMService(apiType, apiKey, modelName, apiUrl, systemPrompt);

        // 显示加载进度
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                Toast.makeText(MainActivity.this, "正在处理，请稍候...", Toast.LENGTH_SHORT).show();
            }
        });

        // 在后台线程中调用LLM API
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    // 调用LLM API分析图片、音频和文本
                    String response;
                    boolean hasValidImages = false;
                    
                    // 检查screenshotFiles中的文件是否存在
                    if (screenshotFiles != null && !screenshotFiles.isEmpty()) {
                        for (File file : screenshotFiles) {
                            if (file != null && file.exists() && file.length() > 0) {
                                hasValidImages = true;
                                break;
                            }
                        }
                    }
                    
                    if (hasValidImages) {
                        response = llmService.analyzeImages(screenshotFiles, audioFile, question);
                    } else if (lastScreenshotFile != null && lastScreenshotFile.exists() && lastScreenshotFile.length() > 0) {
                        response = llmService.analyzeImage(lastScreenshotFile, audioFile, question);
                    } else {
                        // 没有有效图片，只发送文本
                        response = llmService.analyzeImage(null, audioFile, question);
                    }

                    // 保存问答记录到数据库
                    HistoryDatabaseHelper dbHelper = new HistoryDatabaseHelper(MainActivity.this);
                    // 将所有截图路径用逗号分隔存储
                    StringBuilder screenshotPaths = new StringBuilder();
                    if (screenshotFiles != null && !screenshotFiles.isEmpty()) {
                        for (File file : screenshotFiles) {
                            if (file != null && file.exists() && file.length() > 0) {
                                if (screenshotPaths.length() > 0) {
                                    screenshotPaths.append(",");
                                }
                                screenshotPaths.append(file.getAbsolutePath());
                            }
                        }
                    } else if (lastScreenshotFile != null && lastScreenshotFile.exists() && lastScreenshotFile.length() > 0) {
                        screenshotPaths.append(lastScreenshotFile.getAbsolutePath());
                    }
                    // 获取音频文件路径
                    String audioPath = audioFile != null ? audioFile.getAbsolutePath() : null;
                    dbHelper.addHistoryItem(question, response, screenshotPaths.toString(), audioPath);

                    // 启动ResponseActivity显示结果
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            Intent intent = new Intent(MainActivity.this, ResponseActivity.class);
                            intent.putExtra("response", response);
                            intent.putExtra("userInput", question);
                            
                            // 过滤出有效的截图路径
                            ArrayList<String> validScreenshotPaths = new ArrayList<>();
                            if (screenshotFiles != null && !screenshotFiles.isEmpty()) {
                                for (File file : screenshotFiles) {
                                    if (file != null && file.exists() && file.length() > 0) {
                                        validScreenshotPaths.add(file.getAbsolutePath());
                                    }
                                }
                            } else if (lastScreenshotFile != null && lastScreenshotFile.exists() && lastScreenshotFile.length() > 0) {
                                validScreenshotPaths.add(lastScreenshotFile.getAbsolutePath());
                            }
                            
                            if (!validScreenshotPaths.isEmpty()) {
                                if (validScreenshotPaths.size() == 1) {
                                    intent.putExtra("screenshotPath", validScreenshotPaths.get(0));
                                } else {
                                    intent.putExtra("screenshotPaths", validScreenshotPaths.toArray(new String[0]));
                                }
                            }
                            
                            if (audioFile != null) {
                                intent.putExtra("audioPath", audioFile.getAbsolutePath());
                            }
                            startActivity(intent);
                        }
                    });
                } catch (Exception e) {
                    Log.e("MainActivity", "Error processing question", e);
                    final String errorMessage = e.getMessage() != null ? e.getMessage() : "处理问题时出错，请检查API配置和网络连接";
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            Toast.makeText(MainActivity.this, errorMessage, Toast.LENGTH_LONG).show();
                        }
                    });
                }
            }
        }).start();
    }

    private boolean isNetworkConnected() {
        ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
            android.net.Network network = cm.getActiveNetwork();
            if (network != null) {
                android.net.NetworkCapabilities capabilities = cm.getNetworkCapabilities(network);
                return capabilities != null && (capabilities.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) ||
                        capabilities.hasTransport(android.net.NetworkCapabilities.TRANSPORT_CELLULAR) ||
                        capabilities.hasTransport(android.net.NetworkCapabilities.TRANSPORT_ETHERNET));
            }
        } else {
            // 兼容旧版本Android
            NetworkInfo activeNetwork = cm.getActiveNetworkInfo();
            return activeNetwork != null && activeNetwork.isConnectedOrConnecting();
        }
        return false;
    }

    private void startVoiceRecording() {
        // 启动Paddle Speech语音识别
        Log.d("MainActivity", "startVoiceRecording called");
        if (audioRecorder != null) {
            Log.d("MainActivity", "AudioRecorder is not null, isRecording: " + audioRecorder.isRecording());
            if (!audioRecorder.isRecording()) {
                Log.d("MainActivity", "Starting audio recording");
                audioRecorder.startRecording();
                runOnUiThread(() -> {
                    Toast.makeText(MainActivity.this, "请开始说话，松开按钮结束", Toast.LENGTH_SHORT).show();
                });
                Log.d("MainActivity", "Audio recording started");
            } else {
                Log.d("MainActivity", "Audio recording is already in progress");
                runOnUiThread(() -> {
                    Toast.makeText(MainActivity.this, "录音已在进行中", Toast.LENGTH_SHORT).show();
                });
            }
        } else {
            Log.e("MainActivity", "AudioRecorder is null");
            runOnUiThread(() -> {
                Toast.makeText(MainActivity.this, "音频录制器未初始化", Toast.LENGTH_SHORT).show();
            });
        }
    }

    private void stopVoiceRecording() {
        Log.d("MainActivity", "stopVoiceRecording called");
        if (audioRecorder != null) {
            Log.d("MainActivity", "AudioRecorder is not null, isRecording: " + audioRecorder.isRecording());
            if (audioRecorder.isRecording()) {
                Log.d("MainActivity", "Stopping audio recording");
                byte[] audioData = audioRecorder.stopRecording();
                Log.d("MainActivity", "Audio recording stopped, data length: " + (audioData != null ? audioData.length : 0));
                if (audioData != null && audioData.length > 0) {
                    Log.d("MainActivity", "Audio data is valid, saving to file");
                    // 保存音频数据到文件
                    File audioFile = saveAudioData(audioData);
                    Log.d("MainActivity", "Audio file saved: " + (audioFile != null ? audioFile.getAbsolutePath() : "null"));
                    
                    // 清除之前的截图文件，确保使用新的截图
                    screenshotFiles = new ArrayList<>();
                    lastScreenshotFile = null;
                    
                    // 开始截图，截图完成后再处理识别结果
                    Log.d("MainActivity", "Starting screenshots");
                    captureScreenshots(() -> {
                        Log.d("MainActivity", "Screenshots completed, starting voice recognition");
                        // 将语音识别移到后台线程执行，避免阻塞主线程
                        new Thread(() -> {
                            try {
                                // 使用语音服务进行语音识别
                                Log.d("MainActivity", "Calling voiceService.recognize");
                                String recognitionResult = voiceService.recognize(audioData);
                                Log.d("MainActivity", "Voice recognition completed, result: " + recognitionResult);
                                
                                // 在主线程中显示Toast和处理结果
                                runOnUiThread(() -> {
                                    Toast.makeText(MainActivity.this, "识别结果: " + recognitionResult, Toast.LENGTH_SHORT).show();
                                    
                                    // 检查识别结果是否失败
                                    if (recognitionResult.startsWith("语音识别失败") || recognitionResult.startsWith("语音识别服务未初始化")) {
                                        // 识别失败，不跳转结果页
                                        Log.d("MainActivity", "Voice recognition failed, not going to result page");
                                    } else {
                                        // 识别成功，处理识别结果，传递音频文件给结果页但不传递给大模型
                                        Log.d("MainActivity", "Processing voice recognition result");
                                        processQuestion(recognitionResult, audioFile);
                                        Log.d("MainActivity", "Processing voice recognition result with audio file for playback");
                                    }
                                });
                            } catch (Exception e) {
                                Log.e("MainActivity", "Error in voice recognition", e);
                                // 在主线程中显示Toast
                                runOnUiThread(() -> {
                                    Toast.makeText(MainActivity.this, "语音识别异常: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                                });
                            }
                        }).start();
                    });
                } else {
                    Log.d("MainActivity", "Audio data is null or empty");
                    runOnUiThread(() -> {
                        Toast.makeText(MainActivity.this, "录音失败或录音时间过短", Toast.LENGTH_SHORT).show();
                    });
                }
            } else {
                Log.d("MainActivity", "AudioRecorder is not recording");
            }
        } else {
            Log.e("MainActivity", "AudioRecorder is null");
        }
    }
    
    // 保存音频数据到文件
    private File saveAudioData(byte[] audioData) {
        Log.d("MainActivity", "saveAudioData called, audioData length: " + (audioData != null ? audioData.length : 0));
        try {
            // 检查音频数据
            if (audioData == null || audioData.length == 0) {
                Log.e("MainActivity", "Audio data is null or empty");
                return null;
            }
            
            // 获取外部存储目录
            File musicDir = getExternalFilesDir(Environment.DIRECTORY_MUSIC);
            Log.d("MainActivity", "Music directory: " + (musicDir != null ? musicDir.getAbsolutePath() : "null"));
            
            if (musicDir == null) {
                Log.e("MainActivity", "Failed to get music directory");
                return null;
            }
            
            // 确保目录存在
            if (!musicDir.exists()) {
                boolean created = musicDir.mkdirs();
                Log.d("MainActivity", "Created music directory: " + created);
            }
            
            // 创建音频文件
            File audioFile = new File(musicDir,
                    "audio_" + System.currentTimeMillis() + ".wav");
            Log.d("MainActivity", "Audio file path: " + audioFile.getAbsolutePath());
            
            // 写入WAV文件头
            java.io.FileOutputStream fos = new java.io.FileOutputStream(audioFile);
            
            // WAV文件头（使用小端序）
            // RIFF标识
            fos.write("RIFF".getBytes());
            // 文件大小
            fos.write(intToLittleEndian(36 + audioData.length));
            // WAVE标识
            fos.write("WAVE".getBytes());
            // fmt 标识
            fos.write("fmt ".getBytes());
            // 子块大小
            fos.write(intToLittleEndian(16));
            // 格式类型（PCM）
            fos.write(shortToLittleEndian((short) 1));
            // 声道数（单声道）
            fos.write(shortToLittleEndian((short) 1));
            // 采样率
            fos.write(intToLittleEndian(16000));
            // 比特率
            fos.write(intToLittleEndian(32000));
            // 数据块大小
            fos.write(shortToLittleEndian((short) 2));
            // 位深度
            fos.write(shortToLittleEndian((short) 16));
            // data标识
            fos.write("data".getBytes());
            // 数据长度
            fos.write(intToLittleEndian(audioData.length));
            
            // 写入音频数据
            fos.write(audioData);
            
            fos.close();
            
            // 检查文件是否创建成功
            if (audioFile.exists() && audioFile.length() > 0) {
                Log.d("MainActivity", "Audio saved successfully, size: " + audioFile.length() + " bytes");
                Log.d("MainActivity", "Audio saved to: " + audioFile.getAbsolutePath());
                return audioFile;
            } else {
                Log.e("MainActivity", "Audio file not created or empty");
                return null;
            }
        } catch (Exception e) {
            Log.e("MainActivity", "Error saving audio data", e);
            return null;
        }
    }
    
    // 将int转换为小端序字节数组
    private byte[] intToLittleEndian(int value) {
        byte[] bytes = new byte[4];
        bytes[0] = (byte) (value & 0xFF);
        bytes[1] = (byte) ((value >> 8) & 0xFF);
        bytes[2] = (byte) ((value >> 16) & 0xFF);
        bytes[3] = (byte) ((value >> 24) & 0xFF);
        return bytes;
    }
    
    // 将short转换为小端序字节数组
    private byte[] shortToLittleEndian(short value) {
        byte[] bytes = new byte[2];
        bytes[0] = (byte) (value & 0xFF);
        bytes[1] = (byte) ((value >> 8) & 0xFF);
        return bytes;
    }

    private void initSpeechRecognizer() {
        Log.d("MainActivity", "开始初始化语音识别");
        
        // 检查权限
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            Log.e("MainActivity", "缺少录音权限");
            runOnUiThread(() -> {
                Toast.makeText(MainActivity.this, "缺少录音权限", Toast.LENGTH_SHORT).show();
            });
            return;
        }
        
        // 检查设备是否支持语音识别
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            Log.e("MainActivity", "设备不支持语音识别");
            runOnUiThread(() -> {
                Toast.makeText(MainActivity.this, "设备不支持语音识别", Toast.LENGTH_SHORT).show();
            });
            return;
        }
        
        try {
            // 创建语音识别器
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this);
            
            // 检查语音识别器是否创建成功
            if (speechRecognizer == null) {
                Log.e("MainActivity", "语音识别器创建失败");
                runOnUiThread(() -> {
                    Toast.makeText(MainActivity.this, "语音识别初始化失败: 无法创建识别器", Toast.LENGTH_SHORT).show();
                });
                return;
            }
            
            // 设置语音识别参数
            speechRecognizerIntent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            speechRecognizerIntent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            speechRecognizerIntent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.CHINESE.toString());
            speechRecognizerIntent.putExtra(RecognizerIntent.EXTRA_PROMPT, "请说出您的问题");
            
            // 设置识别监听器
            speechRecognizer.setRecognitionListener(new RecognitionListener() {
                @Override
                public void onReadyForSpeech(Bundle params) {
                    Log.d("MainActivity", "准备开始语音识别");
                }

                @Override
                public void onBeginningOfSpeech() {
                    Log.d("MainActivity", "开始说话");
                    // 开始录音
                    startRecording();
                }

                @Override
                public void onRmsChanged(float rmsdB) {
                }

                @Override
                public void onBufferReceived(byte[] buffer) {
                }

                @Override
                public void onEndOfSpeech() {
                    Log.d("MainActivity", "结束说话");
                    // 录音会在VideoRecordEvent.Finalize事件中自动结束
                }

                @Override
                public void onError(int error) {
                    final String errorMessage;
                    switch (error) {
                        case SpeechRecognizer.ERROR_AUDIO:
                            errorMessage = "音频错误";
                            break;
                        case SpeechRecognizer.ERROR_CLIENT:
                            errorMessage = "客户端错误";
                            break;
                        case SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS:
                            errorMessage = "权限不足";
                            break;
                        case SpeechRecognizer.ERROR_NETWORK:
                            errorMessage = "网络错误";
                            break;
                        case SpeechRecognizer.ERROR_NETWORK_TIMEOUT:
                            errorMessage = "网络超时";
                            break;
                        case SpeechRecognizer.ERROR_NO_MATCH:
                            errorMessage = "无匹配结果";
                            break;
                        case SpeechRecognizer.ERROR_RECOGNIZER_BUSY:
                            errorMessage = "识别器繁忙";
                            break;
                        case SpeechRecognizer.ERROR_SERVER:
                            errorMessage = "服务器错误";
                            break;
                        case SpeechRecognizer.ERROR_SPEECH_TIMEOUT:
                            errorMessage = "语音超时";
                            break;
                        default:
                            errorMessage = "未知错误";
                            break;
                    }
                    Log.e("MainActivity", "语音识别错误: " + errorMessage);
                    runOnUiThread(() -> {
                        Toast.makeText(MainActivity.this, "语音识别失败: " + errorMessage, Toast.LENGTH_SHORT).show();
                    });
                }

                @Override
                public void onResults(Bundle results) {
                    ArrayList<String> matches = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                    if (matches != null && !matches.isEmpty()) {
                        final String recognizedText = matches.get(0);
                        Log.d("MainActivity", "识别结果: " + recognizedText);
                        runOnUiThread(() -> {
                            Toast.makeText(MainActivity.this, "识别成功", Toast.LENGTH_SHORT).show();
                            // 清除之前的截图文件，确保使用新的截图
                            screenshotFiles = new ArrayList<>();
                            lastScreenshotFile = null;
                            // 自动发送问题，同时发送录音文件，截图完成后再处理
                            captureScreenshots(() -> {
                                processQuestion(recognizedText, currentAudioFile);
                            });
                        });
                    }
                }

                @Override
                public void onPartialResults(Bundle partialResults) {
                }

                @Override
                public void onEvent(int eventType, Bundle params) {
                }
            });
            
            Log.d("MainActivity", "语音识别初始化成功");
        } catch (Exception e) {
            Log.e("MainActivity", "语音识别初始化异常", e);
            runOnUiThread(() -> {
                Toast.makeText(MainActivity.this, "语音识别初始化失败: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            });
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        // 重新加载截图设置，确保保存的配置立即生效
        loadScreenshotSettings();
    }

    // 清空历史媒体文件
    private void clearMediaFiles() {
        Log.d("MainActivity", "Clearing media files");
        
        // 清空图片文件
        File picturesDir = getExternalFilesDir(Environment.DIRECTORY_PICTURES);
        if (picturesDir != null && picturesDir.exists()) {
            File[] pictureFiles = picturesDir.listFiles();
            if (pictureFiles != null) {
                for (File file : pictureFiles) {
                    if (file.getName().startsWith("screenshot_")) {
                        if (file.delete()) {
                            Log.d("MainActivity", "Deleted picture file: " + file.getName());
                        }
                    }
                }
            }
        }
        
        // 清空音频文件
        File musicDir = getExternalFilesDir(Environment.DIRECTORY_MUSIC);
        if (musicDir != null && musicDir.exists()) {
            File[] audioFiles = musicDir.listFiles();
            if (audioFiles != null) {
                for (File file : audioFiles) {
                    if (file.getName().startsWith("audio_")) {
                        if (file.delete()) {
                            Log.d("MainActivity", "Deleted audio file: " + file.getName());
                        }
                    }
                }
            }
        }
    }
    
    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (screenshotHandler != null) {
            screenshotHandler.removeCallbacksAndMessages(null);
        }
        if (speechRecognizer != null) {
            speechRecognizer.destroy();
        }
        cameraExecutor.shutdown();
    }
}
