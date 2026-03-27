package com.example.englishlearningapp;

import android.util.Base64;
import android.util.Log;
import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.concurrent.TimeUnit;

public class LLMService {

    private static final String TAG = "LLMService";
    private static final MediaType JSON = MediaType.parse("application/json; charset=utf-8");
    private static final MediaType IMAGE = MediaType.parse("image/jpeg");

    private OkHttpClient client;
    private String apiKey;
    private String modelName;
    private API_TYPE apiType;
    private String apiUrl;
    private String systemPrompt;

    public enum API_TYPE {
        OPENAI, ANTHROPIC
    }

    public LLMService(API_TYPE apiType, String apiKey, String modelName, String apiUrl, String systemPrompt) {
        Log.d("LLMService", "Constructor called with systemPrompt: " + (systemPrompt != null ? systemPrompt : "null"));
        this.apiType = apiType;
        this.apiKey = apiKey;
        this.modelName = modelName;
        this.apiUrl = apiUrl != null && !apiUrl.isEmpty() ? apiUrl : "https://api.openai.com/v1/chat/completions";
        // 确保系统提示词不为空
        if (systemPrompt == null || systemPrompt.isEmpty()) {
            this.systemPrompt = "【测试系统提示词】你是一个英语学习助手，根据用户提交的图片，识别所有能识别的物品实体，使用简洁回答，包含中文和对应的英文单词，以及英文单词的常用场景。";
            Log.d("LLMService", "System prompt was null or empty, using default: " + this.systemPrompt);
        } else {
            this.systemPrompt = systemPrompt;
            Log.d("LLMService", "System prompt set: " + this.systemPrompt);
        }
        Log.d("LLMService", "Final system prompt: " + this.systemPrompt);
        this.client = new OkHttpClient.Builder()
                .connectTimeout(60, TimeUnit.SECONDS)
                .readTimeout(60, TimeUnit.SECONDS)
                .writeTimeout(60, TimeUnit.SECONDS)
                .retryOnConnectionFailure(true)
                .build();
    }

    public String analyzeImage(File imageFile, String question) throws IOException, JSONException {
        return analyzeImage(imageFile, null, question);
    }

    public String analyzeAudio(File audioFile, String question) throws IOException, JSONException {
        return analyzeImage(null, audioFile, question);
    }

    public String analyzeImage(File imageFile, File audioFile, String question) throws IOException, JSONException {
        // 检查文件是否存在
        if (imageFile != null) {
            if (!imageFile.exists()) {
                Log.d("LLMService", "Image file does not exist: " + imageFile.getAbsolutePath());
                imageFile = null;
            } else if (imageFile.length() == 0) {
                Log.d("LLMService", "Image file is empty: " + imageFile.getAbsolutePath());
                imageFile = null;
            } else {
                Log.d("LLMService", "Using image file: " + imageFile.getAbsolutePath() + " (size: " + imageFile.length() + " bytes)");
            }
        }
        
        // 语音识别的结果已经作为文本传递，不将音频文件传递给大模型
        if (audioFile != null) {
            Log.d("LLMService", "Audio file provided but not sent to LLM: " + audioFile.getAbsolutePath());
            audioFile = null;
        }
        
        switch (apiType) {
            case OPENAI:
                return analyzeImageWithOpenAI(imageFile, audioFile, question);
            case ANTHROPIC:
                return analyzeImageWithAnthropic(imageFile, audioFile, question);
            default:
                throw new IllegalArgumentException("Unsupported API type");
        }
    }
    
    public String analyzeImages(ArrayList<File> imageFiles, File audioFile, String question) throws IOException, JSONException {
        // 过滤掉不存在或空的文件
        ArrayList<File> validImageFiles = new ArrayList<>();
        for (File imageFile : imageFiles) {
            if (imageFile != null) {
                if (!imageFile.exists()) {
                    Log.d("LLMService", "Image file does not exist: " + imageFile.getAbsolutePath());
                } else if (imageFile.length() == 0) {
                    Log.d("LLMService", "Image file is empty: " + imageFile.getAbsolutePath());
                } else {
                    Log.d("LLMService", "Using image file: " + imageFile.getAbsolutePath() + " (size: " + imageFile.length() + " bytes)");
                    validImageFiles.add(imageFile);
                }
            }
        }
        
        // 语音识别的结果已经作为文本传递，不将音频文件传递给大模型
        if (audioFile != null) {
            Log.d("LLMService", "Audio file provided but not sent to LLM: " + audioFile.getAbsolutePath());
            audioFile = null;
        }
        
        switch (apiType) {
            case OPENAI:
                return analyzeImagesWithOpenAI(validImageFiles, audioFile, question);
            case ANTHROPIC:
                return analyzeImagesWithAnthropic(validImageFiles, audioFile, question);
            default:
                throw new IllegalArgumentException("Unsupported API type");
        }
    }

    private String encodeFileToBase64(File file) throws IOException {
        // 再次检查文件是否存在，确保文件在读取时仍然存在
        if (!file.exists()) {
            throw new IOException("File does not exist: " + file.getAbsolutePath());
        }
        
        if (file.length() == 0) {
            throw new IOException("File is empty: " + file.getAbsolutePath());
        }
        
        Log.d("LLMService", "Reading file: " + file.getAbsolutePath() + " (size: " + file.length() + " bytes)");
        
        FileInputStream fileInputStream = null;
        try {
            fileInputStream = new FileInputStream(file);
            byte[] bytes = new byte[(int) file.length()];
            int bytesRead = fileInputStream.read(bytes);
            
            if (bytesRead != file.length()) {
                throw new IOException("Failed to read entire file: read " + bytesRead + " bytes, expected " + file.length() + " bytes");
            }
            
            Log.d("LLMService", "Successfully read " + bytesRead + " bytes from file");
            return Base64.encodeToString(bytes, Base64.NO_WRAP);
        } finally {
            if (fileInputStream != null) {
                try {
                    fileInputStream.close();
                } catch (IOException e) {
                    Log.e("LLMService", "Error closing file input stream", e);
                }
            }
        }
    }

    private String analyzeImagesWithOpenAI(ArrayList<File> imageFiles, File audioFile, String question) throws IOException, JSONException {
        // OpenAI API endpoint for vision
        String url = this.apiUrl;
        Log.d("LLMService", "Sending request to OpenAI API: " + url);
        Log.d("LLMService", "Using model: " + modelName);
        Log.d("LLMService", "User question: " + question);
        Log.d("LLMService", "Number of images: " + (imageFiles != null ? imageFiles.size() : 0));
        Log.d("LLMService", "Audio file provided: " + (audioFile != null));

        // Create request body
        JSONObject requestBody = new JSONObject();
        requestBody.put("model", modelName);
        JSONArray messages = new JSONArray();
        
        // Add system prompt if provided
        if (systemPrompt != null && !systemPrompt.isEmpty()) {
            Log.d("LLMService", "Adding system prompt to request: " + systemPrompt);
            JSONObject systemMessage = new JSONObject();
            systemMessage.put("role", "system");
            systemMessage.put("content", systemPrompt);
            messages.put(systemMessage);
        } else {
            Log.d("LLMService", "No system prompt provided");
        }
        
        JSONObject message = new JSONObject();
        message.put("role", "user");
        JSONArray content = new JSONArray();
        
        // Add text content
        JSONObject textContent = new JSONObject();
        textContent.put("type", "text");
        textContent.put("text", question);
        content.put(textContent);
        
        // Add image content (base64 encoded) if provided
        for (File imageFile : imageFiles) {
            try {
                String base64Image = encodeFileToBase64(imageFile);
                JSONObject imageContent = new JSONObject();
                imageContent.put("type", "image_url");
                JSONObject imageUrl = new JSONObject();
                imageUrl.put("url", "data:image/jpeg;base64," + base64Image);
                imageContent.put("image_url", imageUrl);
                content.put(imageContent);
                Log.d("LLMService", "Added image content to request: " + imageFile.getAbsolutePath());
            } catch (Exception e) {
                Log.e("LLMService", "Error encoding image", e);
                // 如果编码失败，跳过图像
            }
        }
        
        // Add audio content (base64 encoded) if provided
            if (audioFile != null) {
                try {
                    String base64Audio = encodeFileToBase64(audioFile);
                    JSONObject audioContent = new JSONObject();
                    audioContent.put("type", "audio_url");
                    JSONObject audioUrl = new JSONObject();
                    audioUrl.put("url", "data:audio/wav;base64," + base64Audio);
                    audioContent.put("audio_url", audioUrl);
                    content.put(audioContent);
                    Log.d("LLMService", "Added audio content to request: " + audioFile.getAbsolutePath());
                } catch (Exception e) {
                    Log.e("LLMService", "Error encoding audio", e);
                    // 如果编码失败，跳过音频
                }
            }
        
        message.put("content", content);
        messages.put(message);
        requestBody.put("messages", messages);

        // Create request
        RequestBody body = RequestBody.create(requestBody.toString(), JSON);
        Request request = new Request.Builder()
                .url(url)
                .header("Authorization", "Bearer " + apiKey)
                .header("Content-Type", "application/json")
                .post(body)
                .build();

        // Execute request
        Log.d("LLMService", "Executing API request");
        Response response = client.newCall(request).execute();
        if (!response.isSuccessful()) {
            // 尝试获取详细的错误信息
            String errorBody = "";
            try {
                errorBody = response.body() != null ? response.body().string() : "";
            } catch (Exception e) {
                // 忽略读取错误体的异常
            }
            String errorMessage = "API请求失败: " + response.code() + " " + response.message() + "\n" + errorBody;
            Log.e("LLMService", errorMessage);
            throw new IOException(errorMessage);
        }

        // Parse response
        String responseBody = response.body().string();
        Log.d("LLMService", "Received API response: " + responseBody);
        JSONObject jsonResponse = new JSONObject(responseBody);
        JSONArray choices = jsonResponse.getJSONArray("choices");
        JSONObject choice = choices.getJSONObject(0);
        JSONObject messageResponse = choice.getJSONObject("message");
        String contentResponse = messageResponse.getString("content");
        Log.d("LLMService", "LLM response content: " + contentResponse);
        return contentResponse;
    }

    private String analyzeImageWithOpenAI(File imageFile, File audioFile, String question) throws IOException, JSONException {
        // OpenAI API endpoint for vision
        String url = this.apiUrl;
        Log.d("LLMService", "Sending request to OpenAI API: " + url);
        Log.d("LLMService", "Using model: " + modelName);
        Log.d("LLMService", "User question: " + question);
        Log.d("LLMService", "Image file provided: " + (imageFile != null));
        Log.d("LLMService", "Audio file provided: " + (audioFile != null));

        // Create request body
        JSONObject requestBody = new JSONObject();
        requestBody.put("model", modelName);
        JSONArray messages = new JSONArray();
        
        // Add system prompt if provided
        if (systemPrompt != null && !systemPrompt.isEmpty()) {
            Log.d("LLMService", "Adding system prompt to request: " + systemPrompt);
            JSONObject systemMessage = new JSONObject();
            systemMessage.put("role", "system");
            systemMessage.put("content", systemPrompt);
            messages.put(systemMessage);
        } else {
            Log.d("LLMService", "No system prompt provided");
        }
        
        JSONObject message = new JSONObject();
        message.put("role", "user");
        JSONArray content = new JSONArray();
        
        // Add text content
        JSONObject textContent = new JSONObject();
        textContent.put("type", "text");
        textContent.put("text", question);
        content.put(textContent);
        
        // Add image content (base64 encoded) if provided
        if (imageFile != null) {
            try {
                String base64Image = encodeFileToBase64(imageFile);
                JSONObject imageContent = new JSONObject();
                imageContent.put("type", "image_url");
                JSONObject imageUrl = new JSONObject();
                imageUrl.put("url", "data:image/jpeg;base64," + base64Image);
                imageContent.put("image_url", imageUrl);
                content.put(imageContent);
                Log.d("LLMService", "Added image content to request: " + imageFile.getAbsolutePath());
            } catch (Exception e) {
                Log.e("LLMService", "Error encoding image", e);
                // 如果编码失败，跳过图像
            }
        }
        
        // Add audio content (base64 encoded) if provided
            if (audioFile != null) {
                try {
                    String base64Audio = encodeFileToBase64(audioFile);
                    JSONObject audioContent = new JSONObject();
                    audioContent.put("type", "audio_url");
                    JSONObject audioUrl = new JSONObject();
                    audioUrl.put("url", "data:audio/wav;base64," + base64Audio);
                    audioContent.put("audio_url", audioUrl);
                    content.put(audioContent);
                    Log.d("LLMService", "Added audio content to request: " + audioFile.getAbsolutePath());
                } catch (Exception e) {
                    Log.e("LLMService", "Error encoding audio", e);
                    // 如果编码失败，跳过音频
                }
            }
        
        message.put("content", content);
        messages.put(message);
        requestBody.put("messages", messages);

        // Create request
        RequestBody body = RequestBody.create(requestBody.toString(), JSON);
        Request request = new Request.Builder()
                .url(url)
                .header("Authorization", "Bearer " + apiKey)
                .header("Content-Type", "application/json")
                .post(body)
                .build();

        // Execute request
        Log.d("LLMService", "Executing API request");
        Response response = client.newCall(request).execute();
        if (!response.isSuccessful()) {
            // 尝试获取详细的错误信息
            String errorBody = "";
            try {
                errorBody = response.body() != null ? response.body().string() : "";
            } catch (Exception e) {
                // 忽略读取错误体的异常
            }
            String errorMessage = "API请求失败: " + response.code() + " " + response.message() + "\n" + errorBody;
            Log.e("LLMService", errorMessage);
            throw new IOException(errorMessage);
        }

        // Parse response
        String responseBody = response.body().string();
        Log.d("LLMService", "Received API response: " + responseBody);
        JSONObject jsonResponse = new JSONObject(responseBody);
        JSONArray choices = jsonResponse.getJSONArray("choices");
        JSONObject choice = choices.getJSONObject(0);
        JSONObject messageResponse = choice.getJSONObject("message");
        String contentResponse = messageResponse.getString("content");
        Log.d("LLMService", "LLM response content: " + contentResponse);
        return contentResponse;
    }

    private String analyzeImagesWithAnthropic(ArrayList<File> imageFiles, File audioFile, String question) throws IOException, JSONException {
        // Anthropic API endpoint for vision
        String url = this.apiUrl;
        Log.d("LLMService", "Sending request to Anthropic API: " + url);
        Log.d("LLMService", "Using model: " + modelName);
        Log.d("LLMService", "User question: " + question);
        Log.d("LLMService", "Number of images: " + (imageFiles != null ? imageFiles.size() : 0));
        Log.d("LLMService", "Audio file provided: " + (audioFile != null));

        // Create request body
        JSONObject requestBody = new JSONObject();
        requestBody.put("model", modelName);
        JSONArray messages = new JSONArray();
        
        // Add system prompt if provided
        if (systemPrompt != null && !systemPrompt.isEmpty()) {
            Log.d("LLMService", "Adding system prompt to request: " + systemPrompt);
            JSONObject systemMessage = new JSONObject();
            systemMessage.put("role", "system");
            systemMessage.put("content", systemPrompt);
            messages.put(systemMessage);
        } else {
            Log.d("LLMService", "No system prompt provided");
        }
        
        JSONObject message = new JSONObject();
        message.put("role", "user");
        JSONArray content = new JSONArray();
        
        // Add text content
        JSONObject textContent = new JSONObject();
        textContent.put("type", "text");
        textContent.put("text", question);
        content.put(textContent);
        
        // Add image content (base64 encoded) if provided
        for (File imageFile : imageFiles) {
            try {
                String base64Image = encodeFileToBase64(imageFile);
                JSONObject imageContent = new JSONObject();
                imageContent.put("type", "image");
                JSONObject source = new JSONObject();
                source.put("type", "base64");
                source.put("media_type", "image/jpeg");
                source.put("data", base64Image);
                imageContent.put("source", source);
                content.put(imageContent);
                Log.d("LLMService", "Added image content to Anthropic request: " + imageFile.getAbsolutePath());
            } catch (Exception e) {
                Log.e("LLMService", "Error encoding image", e);
                // 如果编码失败，跳过图像
            }
        }
        
        // Add audio content (base64 encoded) if provided
        if (audioFile != null) {
            try {
                String base64Audio = encodeFileToBase64(audioFile);
                JSONObject audioContent = new JSONObject();
                audioContent.put("type", "audio");
                JSONObject source = new JSONObject();
                source.put("type", "base64");
                source.put("media_type", "audio/wav");
                source.put("data", base64Audio);
                audioContent.put("source", source);
                content.put(audioContent);
                Log.d("LLMService", "Added audio content to Anthropic request: " + audioFile.getAbsolutePath());
            } catch (Exception e) {
                Log.e("LLMService", "Error encoding audio", e);
                // 如果编码失败，跳过音频
            }
        }
        
        message.put("content", content);
        messages.put(message);
        requestBody.put("messages", messages);
        requestBody.put("max_tokens", 1024);

        // Create request
        RequestBody body = RequestBody.create(requestBody.toString(), JSON);
        Request request = new Request.Builder()
                .url(url)
                .header("x-api-key", apiKey)
                .header("Content-Type", "application/json")
                .header("anthropic-version", "2023-06-01")
                .post(body)
                .build();

        // Execute request
        Log.d("LLMService", "Executing API request");
        Response response = client.newCall(request).execute();
        if (!response.isSuccessful()) {
            // 尝试获取详细的错误信息
            String errorBody = "";
            try {
                errorBody = response.body() != null ? response.body().string() : "";
            } catch (Exception e) {
                // 忽略读取错误体的异常
            }
            String errorMessage = "API请求失败: " + response.code() + " " + response.message() + "\n" + errorBody;
            Log.e("LLMService", errorMessage);
            throw new IOException(errorMessage);
        }

        // Parse response
        String responseBody = response.body().string();
        Log.d("LLMService", "Received API response: " + responseBody);
        JSONObject jsonResponse = new JSONObject(responseBody);
        JSONArray contentResponse = jsonResponse.getJSONArray("content");
        JSONObject textResponse = contentResponse.getJSONObject(0);
        String contentText = textResponse.getString("text");
        Log.d("LLMService", "LLM response content: " + contentText);
        return contentText;
    }

    private String analyzeImageWithAnthropic(File imageFile, File audioFile, String question) throws IOException, JSONException {
        // Anthropic API endpoint for vision
        String url = this.apiUrl;
        Log.d("LLMService", "Sending request to Anthropic API: " + url);
        Log.d("LLMService", "Using model: " + modelName);
        Log.d("LLMService", "User question: " + question);
        Log.d("LLMService", "Image file provided: " + (imageFile != null));
        Log.d("LLMService", "Audio file provided: " + (audioFile != null));

        // Create request body
        JSONObject requestBody = new JSONObject();
        requestBody.put("model", modelName);
        JSONArray messages = new JSONArray();
        
        // Add system prompt if provided
        if (systemPrompt != null && !systemPrompt.isEmpty()) {
            Log.d("LLMService", "Adding system prompt to request: " + systemPrompt);
            JSONObject systemMessage = new JSONObject();
            systemMessage.put("role", "system");
            systemMessage.put("content", systemPrompt);
            messages.put(systemMessage);
        } else {
            Log.d("LLMService", "No system prompt provided");
        }
        
        JSONObject message = new JSONObject();
        message.put("role", "user");
        JSONArray content = new JSONArray();
        
        // Add text content
        JSONObject textContent = new JSONObject();
        textContent.put("type", "text");
        textContent.put("text", question);
        content.put(textContent);
        
        // Add image content (base64 encoded) if provided
        if (imageFile != null) {
            try {
                String base64Image = encodeFileToBase64(imageFile);
                JSONObject imageContent = new JSONObject();
                imageContent.put("type", "image");
                JSONObject source = new JSONObject();
                source.put("type", "base64");
                source.put("media_type", "image/jpeg");
                source.put("data", base64Image);
                imageContent.put("source", source);
                content.put(imageContent);
                Log.d("LLMService", "Added image content to Anthropic request: " + imageFile.getAbsolutePath());
            } catch (Exception e) {
                Log.e("LLMService", "Error encoding image", e);
                // 如果编码失败，跳过图像
            }
        }
        
        // Add audio content (base64 encoded) if provided
        if (audioFile != null) {
            try {
                String base64Audio = encodeFileToBase64(audioFile);
                JSONObject audioContent = new JSONObject();
                audioContent.put("type", "audio");
                JSONObject source = new JSONObject();
                source.put("type", "base64");
                source.put("media_type", "audio/wav");
                source.put("data", base64Audio);
                audioContent.put("source", source);
                content.put(audioContent);
                Log.d("LLMService", "Added audio content to Anthropic request: " + audioFile.getAbsolutePath());
            } catch (Exception e) {
                Log.e("LLMService", "Error encoding audio", e);
                // 如果编码失败，跳过音频
            }
        }
        
        message.put("content", content);
        messages.put(message);
        requestBody.put("messages", messages);
        requestBody.put("max_tokens", 1024);

        // Create request
        RequestBody body = RequestBody.create(requestBody.toString(), JSON);
        Request request = new Request.Builder()
                .url(url)
                .header("x-api-key", apiKey)
                .header("Content-Type", "application/json")
                .header("anthropic-version", "2023-06-01")
                .post(body)
                .build();

        // Execute request
        Log.d("LLMService", "Executing API request");
        Response response = client.newCall(request).execute();
        if (!response.isSuccessful()) {
            // 尝试获取详细的错误信息
            String errorBody = "";
            try {
                errorBody = response.body() != null ? response.body().string() : "";
            } catch (Exception e) {
                // 忽略读取错误体的异常
            }
            String errorMessage = "API请求失败: " + response.code() + " " + response.message() + "\n" + errorBody;
            Log.e("LLMService", errorMessage);
            throw new IOException(errorMessage);
        }

        // Parse response
        String responseBody = response.body().string();
        Log.d("LLMService", "Received API response: " + responseBody);
        JSONObject jsonResponse = new JSONObject(responseBody);
        JSONArray contentResponse = jsonResponse.getJSONArray("content");
        JSONObject textResponse = contentResponse.getJSONObject(0);
        String contentText = textResponse.getString("text");
        Log.d("LLMService", "LLM response content: " + contentText);
        return contentText;
    }

    public void setApiKey(String apiKey) {
        this.apiKey = apiKey;
    }

    public void setModelName(String modelName) {
        this.modelName = modelName;
    }

    public void setApiType(API_TYPE apiType) {
        this.apiType = apiType;
    }

    public void setApiUrl(String apiUrl) {
        this.apiUrl = apiUrl;
    }
}
