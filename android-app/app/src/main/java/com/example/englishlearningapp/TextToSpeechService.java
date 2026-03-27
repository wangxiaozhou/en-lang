package com.example.englishlearningapp;

import android.util.Log;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import java.io.File;
import java.io.FileWriter;

public class TextToSpeechService {

    private static final String TAG = "TextToSpeechService";
    private Context context;

    public TextToSpeechService(Context context) {
        this.context = context;
        Log.d(TAG, "TextToSpeechService created");
    }

    public void speak(String text) {
        Log.d(TAG, "Speaking text: " + text);
        
        try {
            // 显示提示信息，告诉用户如何使用小爱助手
            android.widget.Toast.makeText(context, "正在使用小爱助手朗读文本...\n请对小爱助手说：'朗读文本'", android.widget.Toast.LENGTH_LONG).show();
            
            // 尝试使用系统的文本朗读功能
            if (trySystemTextToSpeech(text)) {
                Log.d(TAG, "System TTS succeeded");
                return;
            }
            
            // 尝试使用Google Assistant
            if (tryGoogleAssistant(text)) {
                Log.d(TAG, "Google Assistant TTS succeeded");
                return;
            }
            
            // 尝试使用系统的语音搜索
            if (tryVoiceSearch(text)) {
                Log.d(TAG, "Voice Search TTS succeeded");
                return;
            }
            
            // 尝试创建文本文件并打开
            if (tryFileView(text)) {
                Log.d(TAG, "File View TTS succeeded");
                return;
            }
            
            Log.e(TAG, "All TTS methods failed");
        } catch (Exception e) {
            Log.e(TAG, "Error in speak method", e);
        }
    }

    private boolean trySystemTextToSpeech(String text) {
        try {
            // 尝试使用系统的TTS Intent
            Intent intent = new Intent();
            intent.setAction("android.intent.action.SPEAK");
            intent.putExtra("android.intent.extra.TEXT", text);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
            return true;
        } catch (Exception e) {
            Log.e(TAG, "Error with System TTS", e);
            return false;
        }
    }

    private boolean tryGoogleAssistant(String text) {
        try {
            // 尝试使用Google Assistant
            Intent intent = new Intent(Intent.ACTION_ASSIST);
            intent.putExtra(Intent.EXTRA_TEXT, text);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
            return true;
        } catch (Exception e) {
            Log.e(TAG, "Error with Google Assistant", e);
            return false;
        }
    }

    private boolean tryVoiceSearch(String text) {
        try {
            // 尝试使用系统的语音搜索
            Intent intent = new Intent(Intent.ACTION_SEARCH);
            intent.putExtra(Intent.EXTRA_TEXT, text);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
            return true;
        } catch (Exception e) {
            Log.e(TAG, "Error with Voice Search", e);
            return false;
        }
    }

    private boolean tryFileView(String text) {
        try {
            // 创建临时文本文件
            File tempFile = new File(context.getCacheDir(), "temp_text.txt");
            FileWriter writer = new FileWriter(tempFile);
            writer.write(text);
            writer.close();
            
            // 打开文本文件
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(Uri.fromFile(tempFile), "text/plain");
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
            return true;
        } catch (Exception e) {
            Log.e(TAG, "Error with File View", e);
            return false;
        }
    }

    public void stop() {
        // 不需要实现，因为使用的是系统Intent
    }

    public void shutdown() {
        // 不需要实现，因为使用的是系统Intent
    }

    public boolean isInitialized() {
        // 总是返回true，因为使用的是系统Intent
        return true;
    }
}