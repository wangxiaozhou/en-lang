package com.example.englishlearningapp;

import android.content.Context;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.util.Log;

import java.io.ByteArrayOutputStream;
import java.io.IOException;

public class AudioRecorder {

    private static final String TAG = "AudioRecorder";
    private static final int SAMPLE_RATE = 16000;
    private static final int CHANNEL_CONFIG = AudioFormat.CHANNEL_IN_MONO;
    private static final int AUDIO_FORMAT = AudioFormat.ENCODING_PCM_16BIT;
    private static final int BUFFER_SIZE = AudioRecord.getMinBufferSize(SAMPLE_RATE, CHANNEL_CONFIG, AUDIO_FORMAT);

    private AudioRecord audioRecord;
    private boolean isRecording = false;
    private ByteArrayOutputStream audioStream;
    private Context context;

    public AudioRecorder(Context context) {
        this.context = context;
        Log.d(TAG, "AudioRecorder created");
    }

    // 开始录制
    public void startRecording() {
        try {
            Log.d(TAG, "Starting recording");
            audioRecord = new AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    SAMPLE_RATE,
                    CHANNEL_CONFIG,
                    AUDIO_FORMAT,
                    BUFFER_SIZE
            );

            if (audioRecord.getState() != AudioRecord.STATE_INITIALIZED) {
                Log.e(TAG, "AudioRecord initialization failed");
                return;
            }

            audioStream = new ByteArrayOutputStream();
            isRecording = true;
            audioRecord.startRecording();

            // 开始录制线程
            new Thread(new Runnable() {
                @Override
                public void run() {
                    byte[] buffer = new byte[BUFFER_SIZE];
                    while (isRecording) {
                        int read = audioRecord.read(buffer, 0, buffer.length);
                        if (read > 0) {
                            try {
                                audioStream.write(buffer, 0, read);
                            } catch (Exception e) {
                                Log.e(TAG, "Error writing audio data", e);
                            }
                        }
                    }
                }
            }).start();

            Log.d(TAG, "Recording started");
        } catch (Exception e) {
            Log.e(TAG, "Error starting recording", e);
        }
    }

    // 停止录制
    public byte[] stopRecording() {
        try {
            Log.d(TAG, "Stopping recording");
            isRecording = false;
            if (audioRecord != null) {
                audioRecord.stop();
                audioRecord.release();
                audioRecord = null;
            }

            if (audioStream != null) {
                byte[] audioData = audioStream.toByteArray();
                audioStream.close();
                audioStream = null;
                Log.d(TAG, "Recording stopped, original audio data length: " + audioData.length);
                
                // 压缩音频数据，减少数据大小
                byte[] compressedData = compressAudioData(audioData);
                Log.d(TAG, "Compressed audio data length: " + compressedData.length);
                return compressedData;
            }
            return new byte[0];
        } catch (Exception e) {
            Log.e(TAG, "Error stopping recording", e);
            return new byte[0];
        }
    }
    
    // 压缩音频数据
    private byte[] compressAudioData(byte[] audioData) {
        // 检查音频数据是否有效
        if (audioData == null || audioData.length == 0) {
            Log.d(TAG, "No audio data to compress");
            return audioData;
        }
        
        // 直接返回原始数据，不进行压缩
        Log.d(TAG, "Returning original audio data, length: " + audioData.length);
        return audioData;
    }
    


    // 检查是否正在录制
    public boolean isRecording() {
        return isRecording;
    }

    // 获取采样率
    public int getSampleRate() {
        return SAMPLE_RATE;
    }

    // 获取声道配置
    public int getChannelConfig() {
        return CHANNEL_CONFIG;
    }

    // 获取音频格式
    public int getAudioFormat() {
        return AUDIO_FORMAT;
    }
}
