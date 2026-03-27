package com.example.englishlearningapp;

import android.content.Context;
import android.content.SharedPreferences;
import android.preference.PreferenceManager;
import android.util.Log;

import com.alibaba.nls.client.protocol.NlsClient;
import com.alibaba.nls.client.protocol.OutputFormatEnum;
import com.alibaba.nls.client.protocol.SampleRateEnum;
import com.alibaba.nls.client.protocol.tts.SpeechSynthesizer;
import com.alibaba.nls.client.protocol.tts.SpeechSynthesizerListener;
import com.alibaba.nls.client.protocol.tts.SpeechSynthesizerResponse;
import java.nio.ByteBuffer;
import java.io.File;

import io.netty.util.internal.StringUtil;

public class VoiceServiceFactory {

    private static final String TAG = "VoiceServiceFactory";
    private static final String VOICE_ENGINE_KEY = "voice_engine";
    private static final String DEFAULT_VOICE_ENGINE = "cloud";

    public static VoiceService createVoiceService(Context context) {
        // 获取语音引擎设置
        SharedPreferences preferences = PreferenceManager.getDefaultSharedPreferences(context);
        String voiceEngine = preferences.getString(VOICE_ENGINE_KEY, DEFAULT_VOICE_ENGINE);
        Log.d(TAG, "Creating voice service for engine: " + voiceEngine);

        // 根据设置创建不同的语音服务
        switch (voiceEngine) {
            case "system":
                return new SystemVoiceService(context);
            case "paddle":
                return new PaddleVoiceService(context);
            case "cloud":
            default:
                return new CloudVoiceService(context);
        }
    }

    // 语音服务接口
    public interface VoiceService {
        void init();
        void speak(String text);
        String recognize(byte[] audioData);
        void release();
        boolean isInitialized();
    }

    // 云厂商API语音服务
    private static class CloudVoiceService implements VoiceService {
        private Context context;
        private String cloudProvider;

        public CloudVoiceService(Context context) {
            this.context = context;
            // 获取云厂商设置，默认使用阿里云
            SharedPreferences preferences = PreferenceManager.getDefaultSharedPreferences(context);
            this.cloudProvider = preferences.getString("cloud_provider", "aliyun");
            Log.d(TAG, "CloudVoiceService created with provider: " + cloudProvider);
        }

        @Override
        public void init() {
            Log.d(TAG, "Initializing CloudVoiceService for provider: " + cloudProvider);
            // 初始化云厂商API
            switch (cloudProvider) {
                case "aliyun":
                    initAliyun();
                    break;
                case "tencent":
                    initTencent();
                    break;
                case "baidu":
                    initBaidu();
                    break;
                default:
                    initAliyun(); // 默认使用阿里云
                    break;
            }
        }

        private boolean aliyunInitialized = false;
        private String aliyunAppKey;
        private String aliyunAccessKeyId;
        private String aliyunAccessKeySecret;
        private NlsClient aliyunClient;
        private AccessToken accessToken; // 存储当前的token

        private void initAliyun() {
            Log.d(TAG, "Initializing Alibaba Cloud Voice Service");
            // 从SharedPreferences读取阿里云凭证
            SharedPreferences preferences = PreferenceManager.getDefaultSharedPreferences(context);
            aliyunAppKey = preferences.getString("aliyun_app_key", "");
            aliyunAccessKeyId = preferences.getString("aliyun_access_key_id", "");
            aliyunAccessKeySecret = preferences.getString("aliyun_access_key_secret", "");
            
            Log.d(TAG, "Alibaba Cloud credentials loaded: AppKey=" + aliyunAppKey + ", AccessKeyId=" + aliyunAccessKeyId + ", AccessKeySecret length=" + (aliyunAccessKeySecret != null ? aliyunAccessKeySecret.length() : 0));
            
            // 检查凭证是否为空
            if (aliyunAppKey.isEmpty()) {
                Log.e(TAG, "Alibaba Cloud AppKey is empty");
                aliyunInitialized = false;
                return;
            }
            
            // 在后台线程中执行初始化操作
            new Thread(new Runnable() {
                @Override
                public void run() {
                    try {
                        // 获取token
                        accessToken = new AccessToken(aliyunAccessKeyId, aliyunAccessKeySecret);
                        accessToken.apply();
                        Log.d(TAG, "Got token: " + accessToken.getToken() + ", expire time: " + accessToken.getExpireTime());
                        
                        // 检查token是否需要续期
                        if (accessToken.needRenew()) {
                            Log.d(TAG, "Token needs renewal, renewing...");
                            accessToken.renew();
                            Log.d(TAG, "Token renewed: " + accessToken.getToken() + ", new expire time: " + accessToken.getExpireTime());
                        }
                        
                        // 创建NlsClient实例，指定服务URL
                        Log.d(TAG, "Creating NlsClient instance");
                        String serviceUrl = "wss://nls-gateway-cn-shanghai.aliyuncs.com/ws/v1";
                        Log.d(TAG, "Using service URL: " + serviceUrl);
                        aliyunClient = new NlsClient(serviceUrl, accessToken.getToken());
                        aliyunInitialized = true;
                        Log.d(TAG, "Alibaba Cloud Voice Service initialized successfully");
                    } catch (Exception e) {
                        Log.e(TAG, "Error initializing Alibaba Cloud Voice Service", e);
                        aliyunInitialized = false;
                    }
                }
            }).start();
        }

        private void initTencent() {
            Log.d(TAG, "Initializing Tencent Cloud Voice Service");
            // 初始化腾讯云语音服务
            // 这里需要根据腾讯云语音服务的API进行初始化
        }

        private void initBaidu() {
            Log.d(TAG, "Initializing Baidu Cloud Voice Service");
            // 初始化百度云语音服务
            // 这里需要根据百度云语音服务的API进行初始化
        }

        @Override
        public void speak(String text) {
            Log.d(TAG, "Speaking with CloudVoiceService (" + cloudProvider + "): " + text);
            // 使用云厂商API进行语音合成
            switch (cloudProvider) {
                case "aliyun":
                    speakWithAliyun(text);
                    break;
                case "tencent":
                    speakWithTencent(text);
                    break;
                case "baidu":
                    speakWithBaidu(text);
                    break;
                default:
                    speakWithAliyun(text); // 默认使用阿里云
                    break;
            }
        }

        private void speakWithAliyun(String text) {
        Log.d(TAG, "Speaking with Alibaba Cloud: " + text);
        try {
            // 检查token是否需要续期
            if (accessToken != null && accessToken.needRenew()) {
                Log.d(TAG, "Token needs renewal before speaking, renewing...");
                accessToken.renew();
                Log.d(TAG, "Token renewed: " + accessToken.getToken() + ", new expire time: " + accessToken.getExpireTime());
                // 使用setToken方法更新NlsClient的token
                aliyunClient.setToken(accessToken.getToken());
                Log.d(TAG, "Token updated in existing NlsClient instance using setToken method");
            }
            
            if (aliyunInitialized && aliyunClient != null) {
                Log.d(TAG, "Using Alibaba Cloud credentials: AppKey=" + aliyunAppKey + ", AccessKeyId=" + aliyunAccessKeyId);
                
                // 准备音频播放
                final android.media.AudioTrack audioTrack;
                int sampleRate = 16000; // 16kHz
                int channelConfig = android.media.AudioFormat.CHANNEL_OUT_MONO;
                int audioFormat = android.media.AudioFormat.ENCODING_PCM_16BIT;
                int bufferSize = android.media.AudioTrack.getMinBufferSize(sampleRate, channelConfig, audioFormat);
                audioTrack = new android.media.AudioTrack(
                        android.media.AudioManager.STREAM_MUSIC,
                        sampleRate,
                        channelConfig,
                        audioFormat,
                        bufferSize * 2,
                        android.media.AudioTrack.MODE_STREAM
                );
                audioTrack.play();
                
                // 准备缓存文件
                final java.io.ByteArrayOutputStream audioStream = new java.io.ByteArrayOutputStream();
                final String textHash = generateTextHash(text);
                final File voiceCacheDir = new File(context.getCacheDir(), "voice_cache");
                if (!voiceCacheDir.exists()) {
                    voiceCacheDir.mkdirs();
                }
                final File cacheFile = new File(voiceCacheDir, textHash + ".pcm");
                
                // 创建语音合成实例
                SpeechSynthesizer synthesizer = new SpeechSynthesizer(aliyunClient, new SpeechSynthesizerListener() {
                    @Override
                    public void onComplete(SpeechSynthesizerResponse response) {
                        Log.d(TAG, "Speech synthesis completed: " + response.getStatusText());
                        // 播放完成，停止并释放AudioTrack
                        audioTrack.stop();
                        audioTrack.release();
                        
                        // 保存音频数据到缓存文件
                        try {
                            byte[] audioData = audioStream.toByteArray();
                            if (audioData.length > 0) {
                                java.io.FileOutputStream fos = new java.io.FileOutputStream(cacheFile);
                                fos.write(audioData);
                                fos.close();
                                Log.d(TAG, "Voice cached to: " + cacheFile.getAbsolutePath());
                            }
                        } catch (Exception e) {
                            Log.e(TAG, "Error saving voice cache", e);
                        }
                    }

                    @Override
                    public void onMessage(ByteBuffer message) {
                        Log.d(TAG, "Speech synthesis data arrived, length: " + message.remaining());
                        // 处理合成的音频数据并播放
                        byte[] audioData = new byte[message.remaining()];
                        message.get(audioData);
                        // 播放音频数据
                        audioTrack.write(audioData, 0, audioData.length);
                        // 同时保存到字节流，用于缓存
                        try {
                            audioStream.write(audioData);
                        } catch (Exception e) {
                            Log.e(TAG, "Error writing to audio stream", e);
                        }
                    }

                    @Override
                    public void onFail(SpeechSynthesizerResponse response) {
                        Log.e(TAG, "Speech synthesis failed: " + response.getStatusText());
                        // 发生错误，停止并释放AudioTrack
                        audioTrack.stop();
                        audioTrack.release();
                    }
                });

                // 设置语音合成参数
                synthesizer.setAppKey(aliyunAppKey);
                synthesizer.setText(text);
                synthesizer.setVoice("xiaoyun"); // 语音类型
                synthesizer.setFormat(OutputFormatEnum.PCM); // 音频格式
                synthesizer.setSampleRate(SampleRateEnum.SAMPLE_RATE_16K); // 采样率

                // 开始语音合成
                synthesizer.start();

                // 等待语音合成结束
                synthesizer.waitForComplete(5000); // 5秒超时

                // 关闭语音合成实例
                synthesizer.close();
            } else {
                Log.e(TAG, "Alibaba Cloud client not initialized");
                // 客户端未初始化，使用系统TTS作为备用
                android.speech.tts.TextToSpeech tts = new android.speech.tts.TextToSpeech(context, null);
                tts.setLanguage(java.util.Locale.CHINA);
                tts.speak(text, android.speech.tts.TextToSpeech.QUEUE_FLUSH, null, null);
            }
        } catch (Exception e) {
            Log.e(TAG, "Error in Alibaba Cloud speech synthesis", e);
            // 发生异常时使用系统TTS作为备用
            android.speech.tts.TextToSpeech tts = new android.speech.tts.TextToSpeech(context, null);
            tts.setLanguage(java.util.Locale.CHINA);
            tts.speak(text, android.speech.tts.TextToSpeech.QUEUE_FLUSH, null, null);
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

        private void speakWithTencent(String text) {
            Log.d(TAG, "Speaking with Tencent Cloud: " + text);
            // 使用腾讯云语音合成API
            // 这里需要根据腾讯云语音合成API进行实现
        }

        private void speakWithBaidu(String text) {
            Log.d(TAG, "Speaking with Baidu Cloud: " + text);
            // 使用百度云语音合成API
            // 这里需要根据百度云语音合成API进行实现
        }

        @Override
        public String recognize(byte[] audioData) {
            Log.d(TAG, "Recognizing with CloudVoiceService (" + cloudProvider + ")");
            // 使用云厂商API进行语音识别
            switch (cloudProvider) {
                case "aliyun":
                    return recognizeWithAliyun(audioData);
                case "tencent":
                    return recognizeWithTencent(audioData);
                case "baidu":
                    return recognizeWithBaidu(audioData);
                default:
                    return recognizeWithAliyun(audioData); // 默认使用阿里云
            }
        }

        // 压缩音频数据为Opus格式
        private byte[] compressAudioForAliyun(byte[] audioData) {
            Log.d(TAG, "Compressing audio data for Alibaba Cloud");
            
            // 检查音频数据是否有效
            if (audioData == null || audioData.length == 0) {
                Log.d(TAG, "No audio data to compress");
                return audioData;
            }
            
            android.media.MediaCodec codec = null;
            java.io.ByteArrayOutputStream outputStream = null;
            
            try {
                // 创建临时文件用于存储压缩后的音频
                File tempFile = File.createTempFile("audio", ".opus", context.getCacheDir());
                Log.d(TAG, "Created temp file: " + tempFile.getAbsolutePath());
                
                // 配置MediaMuxer
                android.media.MediaMuxer muxer = new android.media.MediaMuxer(tempFile.getAbsolutePath(), android.media.MediaMuxer.OutputFormat.MUXER_OUTPUT_OGG);
                
                // 创建MediaCodec编码器，设置为Opus格式
                codec = android.media.MediaCodec.createEncoderByType("audio/opus");
                android.media.MediaCodec.BufferInfo bufferInfo = new android.media.MediaCodec.BufferInfo();
                
                // 配置编码器参数
                android.media.MediaFormat format = android.media.MediaFormat.createAudioFormat(
                        "audio/opus", 
                        16000, // 采样率
                        1 // 声道数
                );
                format.setInteger(android.media.MediaFormat.KEY_BIT_RATE, 16000); // 比特率
                format.setInteger(android.media.MediaFormat.KEY_MAX_INPUT_SIZE, audioData.length);
                format.setInteger(android.media.MediaFormat.KEY_COMPLEXITY, 10); // 编码复杂度
                
                // 启动编码器
                codec.configure(format, null, null, android.media.MediaCodec.CONFIGURE_FLAG_ENCODE);
                codec.start();
                
                // 等待编码器输出格式
                boolean formatSet = false;
                int trackIndex = -1;
                
                // 将PCM数据送入编码器
                int inputBufferIndex = codec.dequeueInputBuffer(5000); // 5秒超时
                if (inputBufferIndex >= 0) {
                    java.nio.ByteBuffer inputBuffer = codec.getInputBuffer(inputBufferIndex);
                    if (inputBuffer != null) {
                        inputBuffer.clear();
                        inputBuffer.put(audioData);
                        codec.queueInputBuffer(inputBufferIndex, 0, audioData.length, 0, android.media.MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                    }
                }
                
                // 从编码器获取编码后的Opus数据
                boolean done = false;
                long startTime = System.currentTimeMillis();
                long timeout = 10000; // 10秒超时
                
                while (!done && (System.currentTimeMillis() - startTime) < timeout) {
                    int outputBufferIndex = codec.dequeueOutputBuffer(bufferInfo, 1000); // 1秒超时
                    
                    switch (outputBufferIndex) {
                        case android.media.MediaCodec.INFO_TRY_AGAIN_LATER:
                            // 没有可用的输出缓冲区，短暂等待后继续
                            Thread.sleep(50);
                            break;
                        
                        case android.media.MediaCodec.INFO_OUTPUT_FORMAT_CHANGED:
                            // 输出格式改变，设置MediaMuxer的轨道
                            if (!formatSet) {
                                android.media.MediaFormat outputFormat = codec.getOutputFormat();
                                trackIndex = muxer.addTrack(outputFormat);
                                muxer.start();
                                formatSet = true;
                                Log.d(TAG, "MediaMuxer started with track index: " + trackIndex);
                            }
                            break;
                        
                        default:
                            if (outputBufferIndex >= 0) {
                                java.nio.ByteBuffer outputBuffer = codec.getOutputBuffer(outputBufferIndex);
                                if (outputBuffer != null && bufferInfo.size > 0 && formatSet) {
                                    // 写入数据到MediaMuxer
                                    muxer.writeSampleData(trackIndex, outputBuffer, bufferInfo);
                                }
                                codec.releaseOutputBuffer(outputBufferIndex, false);
                                
                                if ((bufferInfo.flags & android.media.MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                    done = true;
                                }
                            }
                            break;
                    }
                }
                
                // 停止MediaMuxer
                try {
                    muxer.stop();
                    muxer.release();
                } catch (Exception e) {
                    Log.e(TAG, "Error releasing MediaMuxer", e);
                }
                
                // 停止编码器并释放资源
                try {
                    codec.stop();
                    codec.release();
                } catch (Exception e) {
                    Log.e(TAG, "Error releasing MediaCodec", e);
                }
                
                // 读取压缩后的音频数据
                outputStream = new java.io.ByteArrayOutputStream();
                java.io.FileInputStream fis = new java.io.FileInputStream(tempFile);
                byte[] buffer = new byte[4096];
                int read;
                while ((read = fis.read(buffer)) != -1) {
                    outputStream.write(buffer, 0, read);
                }
                fis.close();
                
                // 删除临时文件
                tempFile.delete();
                
                // 获取编码后的Opus数据
                byte[] result = outputStream.toByteArray();
                outputStream.close();
                
                // 检查压缩结果
                if (result.length == 0) {
                    Log.w(TAG, "No compressed data from MediaCodec, returning original");
                    return audioData;
                }
                
                Log.d(TAG, "Audio compression complete, original size: " + audioData.length + ", compressed size: " + result.length);
                return result;
                
            } catch (Exception e) {
                Log.e(TAG, "Error compressing audio data", e);
                return audioData; // 压缩失败时返回原始数据
            } finally {
                // 确保资源被释放
                if (codec != null) {
                    try {
                        codec.stop();
                        codec.release();
                    } catch (Exception e) {
                        Log.e(TAG, "Error releasing MediaCodec", e);
                    }
                }
                if (outputStream != null) {
                    try {
                        outputStream.close();
                    } catch (Exception e) {
                        Log.e(TAG, "Error closing output stream", e);
                    }
                }
            }
        }
        
        private String recognizeWithAliyun(byte[] audioData) {
            Log.d(TAG, "Recognizing with Alibaba Cloud");
            try {
                // 检查token是否需要续期
                if (accessToken != null && accessToken.needRenew()) {
                    Log.d(TAG, "Token needs renewal before recognizing, renewing...");
                    accessToken.renew();
                    Log.d(TAG, "Token renewed: " + accessToken.getToken() + ", new expire time: " + accessToken.getExpireTime());
                    // 使用setToken方法更新NlsClient的token
                    aliyunClient.setToken(accessToken.getToken());
                    Log.d(TAG, "Token updated in existing NlsClient instance using setToken method");
                }
                
                if (aliyunInitialized && aliyunClient != null) {
                    Log.d(TAG, "Using Alibaba Cloud credentials: AppKey=" + aliyunAppKey + ", AccessKeyId=" + aliyunAccessKeyId);
                    Log.d(TAG, "Current token: " + accessToken.getToken() + ", Expire time: " + accessToken.getExpireTime());
                    
                    // 检查音频数据大小
                    Log.d(TAG, "Audio data length: " + (audioData != null ? audioData.length : 0));
                    
                    if (audioData == null || audioData.length == 0) {
                        Log.e(TAG, "Audio data is null or empty");
                        return "语音识别失败: 音频数据为空";
                    }
                    
                    // 不压缩音频数据，直接使用PCM格式
                    byte[] compressedData = audioData;
                    
                    // 创建一个线程安全的StringBuilder来存储识别结果
                    final java.util.concurrent.CountDownLatch latch = new java.util.concurrent.CountDownLatch(1);
                    final StringBuilder recognitionResult = new StringBuilder();
                    final String[] errorMessage = {null};
                    
                    // 创建语音识别实例
                    com.alibaba.nls.client.protocol.asr.SpeechTranscriber transcriber = new com.alibaba.nls.client.protocol.asr.SpeechTranscriber(aliyunClient, new com.alibaba.nls.client.protocol.asr.SpeechTranscriberListener() {

                        @Override
                        public void onTranscriptionResultChange(com.alibaba.nls.client.protocol.asr.SpeechTranscriberResponse response) {
                            Log.d(TAG, "onTranscriptionResultChange - name: SpeechTranscriber, status: " + response.getStatus() + ", result: " + response.getTransSentenceText());
//                            recognitionResult.append(response.getTransSentenceText());
                        }

                        @Override
                        public void onTranscriberStart(com.alibaba.nls.client.protocol.asr.SpeechTranscriberResponse response) {
                            Log.d(TAG, "onTranscriberStart - name: SpeechTranscriber, status: " + response.getStatus());
                        }

                        @Override
                        public void onSentenceBegin(com.alibaba.nls.client.protocol.asr.SpeechTranscriberResponse response) {
                            Log.d(TAG, "onSentenceBegin - name: SpeechTranscriber, status: " + response.getStatus());
                        }

                        @Override
                        public void onSentenceEnd(com.alibaba.nls.client.protocol.asr.SpeechTranscriberResponse response) {
                            Log.d(TAG, "onSentenceEnd - name: SpeechTranscriber, status: " + response.getStatus() + ", result: " + response.getTransSentenceText());
                            recognitionResult.append(response.getTransSentenceText());
                        }

                        @Override
                        public void onTranscriptionComplete(com.alibaba.nls.client.protocol.asr.SpeechTranscriberResponse response) {
                            Log.d(TAG, "onTranscriptionComplete - name: SpeechTranscriber, status: " + response.getStatus() + ", result: " + recognitionResult.toString());
                            Log.d(TAG, "Transcription complete status text: " + response.getStatusText());
                            if(!StringUtil.isNullOrEmpty(response.getTransSentenceText())){
                                recognitionResult.append(response.getTransSentenceText());
                            }
                            latch.countDown();
                        }

                        @Override
                        public void onFail(com.alibaba.nls.client.protocol.asr.SpeechTranscriberResponse response) {
                            Log.e(TAG, "onFail - name: SpeechTranscriber, status: " + response.getStatus() + ", error: " + response.getStatusText());
                            Log.e(TAG, "Failure task id: " + response.getTaskId());
                            errorMessage[0] = "语音识别失败: " + response.getStatusText();
                            latch.countDown();
                        }
                    });

                    // 设置语音识别参数
                    transcriber.setAppKey(aliyunAppKey);
                    transcriber.setFormat(com.alibaba.nls.client.protocol.InputFormatEnum.PCM); // 音频格式，使用PCM格式
                    transcriber.setSampleRate(com.alibaba.nls.client.protocol.SampleRateEnum.SAMPLE_RATE_16K); // 采样率
                    transcriber.setEnableIntermediateResult(false); // 启用中间结果
                    transcriber.setEnablePunctuation(true); // 启用标点
                    transcriber.setEnableITN(true); // 数字12133

                    // 开始语音识别
                    transcriber.start();

                    // 分块发送压缩后的音频数据
                    if (compressedData.length > 32000) {
                        Log.d(TAG, "Compressed audio data length: " + compressedData.length + ", sending in chunks");
                        int chunkSize = 32000;
                        int totalChunks = (compressedData.length + chunkSize - 1) / chunkSize;
                        for (int i = 0; i < totalChunks; i++) {
                            int start = i * chunkSize;
                            int end = Math.min(start + chunkSize, compressedData.length);
                            byte[] chunk = new byte[end - start];
                            System.arraycopy(compressedData, start, chunk, 0, chunk.length);
                            transcriber.send(chunk);
                            Log.d(TAG, "Sent chunk " + (i + 1) + " of " + totalChunks + ", size: " + chunk.length);
                            // 每100ms发送一次
                            if (i < totalChunks - 1) {
                                try {
                                    Thread.sleep(100);
                                } catch (InterruptedException e) {
                                    Log.e(TAG, "Error sleeping between chunks", e);
                                }
                            }
                        }
                    } else {
                        // 小于或等于32000字节，直接发送
                        transcriber.send(compressedData);
                        Log.d(TAG, "Compressed audio data sent successfully, length: " + compressedData.length);
                    }

                    // 结束语音识别
                    try {
                        // 直接调用stop()，捕获可能的异常
                        transcriber.stop();
                        Log.d(TAG, "Transcriber stopped successfully");
                    } catch (Exception e) {
                        Log.e(TAG, "Error stopping transcriber", e);
                    }
                    
                    // 等待语音识别完成
                    try {
                        // 最多等待5秒
                        Log.d(TAG, "Waiting for transcription to complete...");
                        long startTime = System.currentTimeMillis();
                        if (!latch.await(5, java.util.concurrent.TimeUnit.SECONDS)) {
                            long elapsedTime = System.currentTimeMillis() - startTime;
                            Log.w(TAG, "Transcription timeout after " + elapsedTime + "ms");
                            Log.w(TAG, "Current recognition result: " + recognitionResult.toString());
                            Log.w(TAG, "Error message: " + (errorMessage[0] != null ? errorMessage[0] : "null"));
                            // 如果已经有识别结果，不要因为超时而返回失败
                            if (recognitionResult.length() > 0) {
                                Log.d(TAG, "Recognition result available despite timeout, using it");
                            } else {
                                errorMessage[0] = "语音识别失败: 超时";
                            }
                        } else {
                            long elapsedTime = System.currentTimeMillis() - startTime;
                            Log.d(TAG, "Transcription completed in " + elapsedTime + "ms");
                        }
                    } catch (InterruptedException e) {
                        Log.e(TAG, "Error waiting for transcription", e);
                        errorMessage[0] = "语音识别失败: 线程中断";
                    }

                    // 关闭语音识别实例
                    try {
                        transcriber.close();
                    } catch (Exception e) {
                        Log.e(TAG, "Error closing transcriber", e);
                    }

                    // 返回识别结果
                    if (errorMessage[0] != null) {
                        return errorMessage[0];
                    }
                    String result = recognitionResult.toString();
                    if (result.isEmpty()) {
                        return "语音识别失败: 未识别到任何内容";
                    } else {
                        return result;
                    }
                } else {
                    Log.e(TAG, "Alibaba Cloud client not initialized");
                    return "语音识别服务未初始化";
                }
            } catch (Exception e) {
                Log.e(TAG, "Error in Alibaba Cloud speech recognition", e);
                return "语音识别失败: " + e.getMessage();
            }
        }

        private String recognizeWithTencent(byte[] audioData) {
            Log.d(TAG, "Recognizing with Tencent Cloud");
            // 使用腾讯云语音识别API
            // 这里需要根据腾讯云语音识别API进行实现
            return "Tencent Cloud recognition result";
        }

        private String recognizeWithBaidu(byte[] audioData) {
            Log.d(TAG, "Recognizing with Baidu Cloud");
            // 使用百度云语音识别API
            // 这里需要根据百度云语音识别API进行实现
            return "Baidu Cloud recognition result";
        }

        @Override
        public void release() {
            Log.d(TAG, "Releasing CloudVoiceService for provider: " + cloudProvider);
            // 释放云厂商API资源
            if (aliyunClient != null) {
                aliyunClient.shutdown();
                aliyunClient = null;
            }
            aliyunInitialized = false;
        }

        @Override
        public boolean isInitialized() {
            return aliyunInitialized;
        }
    }

    // 系统自带引擎语音服务
    private static class SystemVoiceService implements VoiceService {
        private Context context;
        private TextToSpeechService ttsService;

        public SystemVoiceService(Context context) {
            this.context = context;
            this.ttsService = new TextToSpeechService(context);
            Log.d(TAG, "SystemVoiceService created");
        }

        @Override
        public void init() {
            Log.d(TAG, "Initializing SystemVoiceService");
            // 初始化系统TTS
        }

        @Override
        public void speak(String text) {
            Log.d(TAG, "Speaking with SystemVoiceService: " + text);
            // 使用系统TTS进行语音合成
            ttsService.speak(text);
        }

        @Override
        public String recognize(byte[] audioData) {
            Log.d(TAG, "Recognizing with SystemVoiceService");
            // 使用系统语音识别
            // 这里需要实现系统语音识别
            return "System recognition result";
        }

        @Override
        public void release() {
            Log.d(TAG, "Releasing SystemVoiceService");
            // 释放系统TTS资源
            ttsService.shutdown();
        }

        @Override
        public boolean isInitialized() {
            return true;
        }
    }

    // Paddle本地化模型语音服务
    private static class PaddleVoiceService implements VoiceService {
        private Context context;
        private PaddleSpeechService paddleSpeechService;

        public PaddleVoiceService(Context context) {
            this.context = context;
            this.paddleSpeechService = new PaddleSpeechService(context);
            Log.d(TAG, "PaddleVoiceService created");
        }

        @Override
        public void init() {
            Log.d(TAG, "Initializing PaddleVoiceService");
            // 初始化Paddle Speech
            paddleSpeechService.initASR();
            paddleSpeechService.initTTS();
        }

        @Override
        public void speak(String text) {
            Log.d(TAG, "Speaking with PaddleVoiceService: " + text);
            // 使用Paddle Speech进行语音合成
            paddleSpeechService.synthesize(text);
        }

        @Override
        public String recognize(byte[] audioData) {
            Log.d(TAG, "Recognizing with PaddleVoiceService");
            // 使用Paddle Speech进行语音识别
            return paddleSpeechService.recognize(audioData);
        }

        @Override
        public void release() {
            Log.d(TAG, "Releasing PaddleVoiceService");
            // 释放Paddle Speech资源
            paddleSpeechService.release();
        }

        @Override
        public boolean isInitialized() {
            return paddleSpeechService.isInitialized();
        }
    }
}