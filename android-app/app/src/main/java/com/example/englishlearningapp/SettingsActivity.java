package com.example.englishlearningapp;

import androidx.appcompat.app.AppCompatActivity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.preference.PreferenceManager;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

public class SettingsActivity extends AppCompatActivity {

    private RadioGroup apiTypeRadioGroup;
    private EditText apiKeyEditText;
    private EditText modelNameEditText;
    private EditText apiUrlEditText;
    private EditText systemPromptEditText;
    private RadioGroup voiceTypeRadioGroup;
    private RadioGroup voiceEngineRadioGroup;
    private RadioGroup cloudProviderRadioGroup;
    private EditText aliyunAppKeyEditText;
    private EditText aliyunAccessKeyIdEditText;
    private EditText aliyunAccessKeySecretEditText;
    private Button toggleAliyunPasswordButton;
    private SeekBar screenshotIntervalSeekBar;
    private SeekBar screenshotDurationSeekBar;
    private SeekBar maxScreenshotsSeekBar;
    private TextView screenshotIntervalValue;
    private TextView screenshotDurationValue;
    private TextView maxScreenshotsValue;
    private Button saveButton;
    private Button privacyPolicyButton;
    private Button togglePasswordButton;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        apiTypeRadioGroup = findViewById(R.id.apiTypeRadioGroup);
        apiKeyEditText = findViewById(R.id.apiKeyEditText);
        modelNameEditText = findViewById(R.id.modelNameEditText);
        apiUrlEditText = findViewById(R.id.apiUrlEditText);
        systemPromptEditText = findViewById(R.id.systemPromptEditText);
        voiceTypeRadioGroup = findViewById(R.id.voiceTypeRadioGroup);
        voiceEngineRadioGroup = findViewById(R.id.voiceEngineRadioGroup);
        cloudProviderRadioGroup = findViewById(R.id.cloudProviderRadioGroup);
        aliyunAppKeyEditText = findViewById(R.id.aliyunAppKeyEditText);
        aliyunAccessKeyIdEditText = findViewById(R.id.aliyunAccessKeyIdEditText);
        aliyunAccessKeySecretEditText = findViewById(R.id.aliyunAccessKeySecretEditText);
        toggleAliyunPasswordButton = findViewById(R.id.toggleAliyunPasswordButton);
        screenshotIntervalSeekBar = findViewById(R.id.screenshotIntervalSeekBar);
        screenshotDurationSeekBar = findViewById(R.id.screenshotDurationSeekBar);
        maxScreenshotsSeekBar = findViewById(R.id.maxScreenshotsSeekBar);
        screenshotIntervalValue = findViewById(R.id.screenshotIntervalValue);
        screenshotDurationValue = findViewById(R.id.screenshotDurationValue);
        maxScreenshotsValue = findViewById(R.id.maxScreenshotsValue);
        saveButton = findViewById(R.id.saveButton);
        privacyPolicyButton = findViewById(R.id.privacyPolicyButton);
        Button keyboardSettingsButton = findViewById(R.id.keyboardSettingsButton);
        togglePasswordButton = findViewById(R.id.togglePasswordButton);

        // 设置截图间隔的SeekBar，只支持100、200、500、1000
        screenshotIntervalSeekBar.setMin(0);
        screenshotIntervalSeekBar.setMax(3);
        screenshotIntervalSeekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                int[] intervals = {100, 200, 500, 1000};
                int selectedInterval = intervals[progress];
                screenshotIntervalValue.setText(selectedInterval + "ms");
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        screenshotDurationSeekBar.setMin(1);
        screenshotDurationSeekBar.setMax(10);
        screenshotDurationSeekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                screenshotDurationValue.setText(progress + "秒");
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        maxScreenshotsSeekBar.setMin(5);
        maxScreenshotsSeekBar.setMax(30);
        maxScreenshotsSeekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                maxScreenshotsValue.setText(String.valueOf(progress));
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        // Load saved settings
        loadSettings();

        saveButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                saveSettings();
                Toast.makeText(SettingsActivity.this, "设置已保存", Toast.LENGTH_SHORT).show();
                finish();
            }
        });

        privacyPolicyButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(SettingsActivity.this, PrivacyPolicyActivity.class));
            }
        });

        keyboardSettingsButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                // 打开系统输入法设置页面
                Intent intent = new Intent(android.provider.Settings.ACTION_INPUT_METHOD_SETTINGS);
                startActivity(intent);
            }
        });

        togglePasswordButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (apiKeyEditText.getInputType() == android.text.InputType.TYPE_CLASS_TEXT) {
                    // 当前是明文，切换为密码
                    apiKeyEditText.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
                    togglePasswordButton.setText("显示");
                } else {
                    // 当前是密码，切换为明文
                    apiKeyEditText.setInputType(android.text.InputType.TYPE_CLASS_TEXT);
                    togglePasswordButton.setText("隐藏");
                }
                // 移动光标到文本末尾
                apiKeyEditText.setSelection(apiKeyEditText.getText().length());
            }
        });

        toggleAliyunPasswordButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (aliyunAccessKeySecretEditText.getInputType() == android.text.InputType.TYPE_CLASS_TEXT) {
                    // 当前是明文，切换为密码
                    aliyunAccessKeySecretEditText.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
                    toggleAliyunPasswordButton.setText("显示");
                } else {
                    // 当前是密码，切换为明文
                    aliyunAccessKeySecretEditText.setInputType(android.text.InputType.TYPE_CLASS_TEXT);
                    toggleAliyunPasswordButton.setText("隐藏");
                }
                // 移动光标到文本末尾
                aliyunAccessKeySecretEditText.setSelection(aliyunAccessKeySecretEditText.getText().length());
            }
        });


    }

    private void loadSettings() {
        SharedPreferences preferences = PreferenceManager.getDefaultSharedPreferences(this);
        String apiType = preferences.getString("api_type", "openai");
        String apiKey = preferences.getString("api_key", "");
        String modelName = preferences.getString("model_name", "gpt-4o");
        String apiUrl = preferences.getString("api_url", "https://api.openai.com/v1/chat/completions");
        String systemPrompt = preferences.getString("system_prompt", "你是一个英语学习助手，根据用户提交的图片，识别所有能识别的物品实体，使用简洁回答，包含中文和对应的英文单词，以及英文单词的常用场景。");
        String voiceType = preferences.getString("voice_type", "default");
        String voiceEngine = preferences.getString("voice_engine", "cloud");
        String cloudProvider = preferences.getString("cloud_provider", "aliyun");
        String aliyunAppKey = preferences.getString("aliyun_app_key", "");
        String aliyunAccessKeyId = preferences.getString("aliyun_access_key_id", "");
        String aliyunAccessKeySecret = preferences.getString("aliyun_access_key_secret", "");
        int screenshotInterval = 500;
        int screenshotDuration = 5;
        int maxScreenshots = 15;
        
        try {
            // 尝试使用getInt获取整数值
            screenshotInterval = preferences.getInt("screenshot_interval", 500);
            screenshotDuration = preferences.getInt("screenshot_duration", 5);
            maxScreenshots = preferences.getInt("max_screenshots", 15);
        } catch (ClassCastException e) {
            // 如果类型转换失败，尝试使用getString
            try {
                String intervalStr = preferences.getString("screenshot_interval", "500");
                screenshotInterval = Integer.parseInt(intervalStr);
                String durationStr = preferences.getString("screenshot_duration", "5");
                screenshotDuration = Integer.parseInt(durationStr);
                String maxScreenshotsStr = preferences.getString("max_screenshots", "15");
                maxScreenshots = Integer.parseInt(maxScreenshotsStr);
            } catch (Exception ex) {
                // 如果仍然失败，使用默认值
            }
        } catch (Exception e) {
            // 如果其他错误，使用默认值
        }

        if (apiType.equals("openai")) {
            apiTypeRadioGroup.check(R.id.openaiRadioButton);
        } else {
            apiTypeRadioGroup.check(R.id.anthropicRadioButton);
        }

        if (voiceType.equals("default")) {
            voiceTypeRadioGroup.check(R.id.defaultVoiceRadioButton);
        } else if (voiceType.equals("male")) {
            voiceTypeRadioGroup.check(R.id.maleVoiceRadioButton);
        } else {
            voiceTypeRadioGroup.check(R.id.femaleVoiceRadioButton);
        }

        if (voiceEngine.equals("cloud")) {
            voiceEngineRadioGroup.check(R.id.cloudVoiceEngineRadioButton);
        } else if (voiceEngine.equals("system")) {
            voiceEngineRadioGroup.check(R.id.systemVoiceEngineRadioButton);
        } else {
            voiceEngineRadioGroup.check(R.id.paddleVoiceEngineRadioButton);
        }

        if (cloudProvider.equals("aliyun")) {
            cloudProviderRadioGroup.check(R.id.aliyunRadioButton);
        } else if (cloudProvider.equals("tencent")) {
            cloudProviderRadioGroup.check(R.id.tencentRadioButton);
        } else {
            cloudProviderRadioGroup.check(R.id.baiduRadioButton);
        }

        apiKeyEditText.setText(apiKey);
        modelNameEditText.setText(modelName);
        apiUrlEditText.setText(apiUrl);
        systemPromptEditText.setText(systemPrompt);
        aliyunAppKeyEditText.setText(aliyunAppKey);
        aliyunAccessKeyIdEditText.setText(aliyunAccessKeyId);
        aliyunAccessKeySecretEditText.setText(aliyunAccessKeySecret);
        
        // 将实际间隔值映射到SeekBar位置
        int[] intervals = {100, 200, 500, 1000};
        int seekBarPosition = 2; // 默认500ms
        for (int i = 0; i < intervals.length; i++) {
            if (intervals[i] == screenshotInterval) {
                seekBarPosition = i;
                break;
            }
        }
        screenshotIntervalSeekBar.setProgress(seekBarPosition);
        screenshotDurationSeekBar.setProgress(screenshotDuration);
        maxScreenshotsSeekBar.setProgress(maxScreenshots);
        screenshotIntervalValue.setText(screenshotInterval + "ms");
        screenshotDurationValue.setText(screenshotDuration + "秒");
        maxScreenshotsValue.setText(String.valueOf(maxScreenshots));
    }

    private void saveSettings() {
        SharedPreferences preferences = PreferenceManager.getDefaultSharedPreferences(this);
        SharedPreferences.Editor editor = preferences.edit();

        int selectedApiId = apiTypeRadioGroup.getCheckedRadioButtonId();
        String apiType = selectedApiId == R.id.openaiRadioButton ? "openai" : "anthropic";

        int selectedVoiceId = voiceTypeRadioGroup.getCheckedRadioButtonId();
        String voiceType = "default";
        if (selectedVoiceId == R.id.maleVoiceRadioButton) {
            voiceType = "male";
        } else if (selectedVoiceId == R.id.femaleVoiceRadioButton) {
            voiceType = "female";
        }

        int selectedVoiceEngineId = voiceEngineRadioGroup.getCheckedRadioButtonId();
        String voiceEngine = "cloud";
        if (selectedVoiceEngineId == R.id.systemVoiceEngineRadioButton) {
            voiceEngine = "system";
        } else if (selectedVoiceEngineId == R.id.paddleVoiceEngineRadioButton) {
            voiceEngine = "paddle";
        }

        int selectedCloudProviderId = cloudProviderRadioGroup.getCheckedRadioButtonId();
        String cloudProvider = "aliyun";
        if (selectedCloudProviderId == R.id.tencentRadioButton) {
            cloudProvider = "tencent";
        } else if (selectedCloudProviderId == R.id.baiduRadioButton) {
            cloudProvider = "baidu";
        }

        editor.putString("api_type", apiType);
        editor.putString("api_key", apiKeyEditText.getText().toString());
        editor.putString("model_name", modelNameEditText.getText().toString());
        editor.putString("api_url", apiUrlEditText.getText().toString());
        editor.putString("system_prompt", systemPromptEditText.getText().toString());
        editor.putString("voice_type", voiceType);
        editor.putString("voice_engine", voiceEngine);
        editor.putString("cloud_provider", cloudProvider);
        editor.putString("aliyun_app_key", aliyunAppKeyEditText.getText().toString());
        editor.putString("aliyun_access_key_id", aliyunAccessKeyIdEditText.getText().toString());
        editor.putString("aliyun_access_key_secret", aliyunAccessKeySecretEditText.getText().toString());
        // 将SeekBar位置映射到实际间隔值
        int[] intervals = {100, 200, 500, 1000};
        int selectedInterval = intervals[screenshotIntervalSeekBar.getProgress()];
        editor.putInt("screenshot_interval", selectedInterval);
        editor.putInt("screenshot_duration", screenshotDurationSeekBar.getProgress());
        editor.putInt("max_screenshots", maxScreenshotsSeekBar.getProgress());
        editor.apply();
    }
}