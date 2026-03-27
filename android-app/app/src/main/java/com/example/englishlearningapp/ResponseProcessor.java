package com.example.englishlearningapp;

import android.util.Log;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;

public class ResponseProcessor {

    private static final String TAG = "ResponseProcessor";

    public static class EnglishLearningContent {
        public String mainResponse;
        public List<ItemContent> itemsList;

        public EnglishLearningContent() {
            this.itemsList = new ArrayList<>();
        }
    }

    public static class ItemContent {
        public String cnName;
        public String enName;
        public String vocabularyLearning;
        public String grammarExplanation;
        public String contextDialogue;

        public ItemContent(String cnName, String enName) {
            this.cnName = cnName;
            this.enName = enName;
            this.vocabularyLearning = "";
            this.grammarExplanation = "";
            this.contextDialogue = "";
        }
    }

    public static class Vocabulary {
        public String word;
        public String meaning;
        public String example;

        public Vocabulary(String word, String meaning, String example) {
            this.word = word;
            this.meaning = meaning;
            this.example = example;
        }
    }

    public static EnglishLearningContent processResponse(String response) {
        EnglishLearningContent content = new EnglishLearningContent();

        try {
            // 解析LLM返回的响应
            // 格式：json外的内容作为响应内容，json中的数据分别解析到词汇学习、语法解释、语境对话中
            
            // 分离json外的内容和json部分
            int jsonStart = response.indexOf('{');
            if (jsonStart != -1) {
                // 提取json外的内容作为mainResponse
                content.mainResponse = response.substring(0, jsonStart).trim();
                
                // 提取json部分并解析
                String jsonPart = response.substring(jsonStart);
                parseJSON(content, jsonPart);
            } else {
                // 没有json部分，直接作为mainResponse
                content.mainResponse = response;
            }

        } catch (Exception e) {
            Log.e(TAG, "Error processing response", e);
            content.mainResponse = "处理响应时出错，请重试";
        }

        return content;
    }

    private static void parseJSON(EnglishLearningContent content, String jsonPart) {
        try {
            if (jsonPart == null || jsonPart.isEmpty()) {
                Log.e(TAG, "JSON part is null or empty");
                return;
            }
            
            // 解析整个JSON对象
            JSONObject rootObject = new JSONObject(jsonPart);
            
            // 提取names字段作为mainResponse
            if (rootObject.has("names")) {
                try {
                    String names = rootObject.getString("names");
                    if (!names.isEmpty()) {
                        content.mainResponse = names;
                    }
                } catch (Exception e) {
                    Log.e(TAG, "Error parsing names field", e);
                }
            }
            
            // 提取list数组并解析
            if (rootObject.has("list")) {
                try {
                    JSONArray listArray = rootObject.getJSONArray("list");
                    for (int i = 0; i < listArray.length(); i++) {
                        try {
                            JSONObject item = listArray.getJSONObject(i);
                            String enName = item.optString("en_name", "");
                            String cnName = item.optString("cn_name", "");
                            
                            // 创建物品内容对象
                            ItemContent itemContent = new ItemContent(cnName, enName);
                            
                            // 提取词汇学习内容
                            if (item.has("vocabulary_learning")) {
                                try {
                                    JSONObject vocabularyLearning = item.getJSONObject("vocabulary_learning");
                                    String phonetic = vocabularyLearning.optString("phonetic", "");
                                    String partOfSpeech = vocabularyLearning.optString("part_of_speech", "");
                                    String memoryMethod = vocabularyLearning.optString("memory_method", "");
                                    
                                    // 构建词汇学习文本
                                    StringBuilder vocabularyText = new StringBuilder();
                                    if (!phonetic.isEmpty()) {
                                        vocabularyText.append("发音: ").append(phonetic).append("\n");
                                    }
                                    if (!partOfSpeech.isEmpty()) {
                                        vocabularyText.append("词性: ").append(partOfSpeech).append("\n");
                                    }
                                    if (!memoryMethod.isEmpty()) {
                                        vocabularyText.append("记忆方法: ").append(memoryMethod).append("\n");
                                    }
                                    
                                    // 添加相关词汇
                                    if (vocabularyLearning.has("related_words")) {
                                        try {
                                            JSONArray relatedWords = vocabularyLearning.getJSONArray("related_words");
                                            if (relatedWords.length() > 0) {
                                                vocabularyText.append("相关词汇: ");
                                                for (int j = 0; j < relatedWords.length(); j++) {
                                                    try {
                                                        vocabularyText.append(relatedWords.getString(j));
                                                        if (j < relatedWords.length() - 1) {
                                                            vocabularyText.append(", ");
                                                        }
                                                    } catch (Exception e) {
                                                        Log.e(TAG, "Error parsing related word at index " + j, e);
                                                    }
                                                }
                                                vocabularyText.append("\n");
                                            }
                                        } catch (Exception e) {
                                            Log.e(TAG, "Error parsing related words", e);
                                        }
                                    }
                                    
                                    itemContent.vocabularyLearning = vocabularyText.toString();
                                } catch (Exception e) {
                                    Log.e(TAG, "Error parsing vocabulary learning", e);
                                }
                            }
                            
                            // 提取语法解释
                            if (item.has("grammar_explanation")) {
                                try {
                                    JSONObject grammarExplanation = item.getJSONObject("grammar_explanation");
                                    String sentencePattern = grammarExplanation.optString("sentence_pattern", "");
                                    String keyGrammar = grammarExplanation.optString("key_grammar", "");
                                    String usageNotes = grammarExplanation.optString("usage_notes", "");
                                    
                                    // 构建语法解释文本
                                    StringBuilder grammarText = new StringBuilder();
                                    if (!sentencePattern.isEmpty()) {
                                        grammarText.append("句型: ").append(sentencePattern).append("\n");
                                    }
                                    if (!keyGrammar.isEmpty()) {
                                        grammarText.append("核心语法: ").append(keyGrammar).append("\n");
                                    }
                                    if (!usageNotes.isEmpty()) {
                                        grammarText.append("使用说明: ").append(usageNotes).append("\n");
                                    }
                                    
                                    itemContent.grammarExplanation = grammarText.toString();
                                } catch (Exception e) {
                                    Log.e(TAG, "Error parsing grammar explanation", e);
                                }
                            }
                            
                            // 提取语境对话
                            if (item.has("context_dialogue")) {
                                try {
                                    JSONObject contextDialogue = item.getJSONObject("context_dialogue");
                                    
                                    // 构建对话文本
                                    StringBuilder dialogueText = new StringBuilder();
                                    
                                    // 添加英文对话
                                    if (contextDialogue.has("conversation")) {
                                        try {
                                            JSONArray conversation = contextDialogue.getJSONArray("conversation");
                                            for (int j = 0; j < conversation.length(); j++) {
                                                try {
                                                    JSONObject line = conversation.getJSONObject(j);
                                                    String speaker = line.optString("speaker", "");
                                                    String text = line.optString("line", "");
                                                    dialogueText.append(speaker).append(": ").append(text).append("\n");
                                                } catch (Exception e) {
                                                    Log.e(TAG, "Error parsing conversation line at index " + j, e);
                                                }
                                            }
                                        } catch (Exception e) {
                                            Log.e(TAG, "Error parsing conversation", e);
                                        }
                                    }
                                    
                                    // 添加中文翻译
                                    if (contextDialogue.has("translation")) {
                                        try {
                                            JSONArray translation = contextDialogue.getJSONArray("translation");
                                            if (translation.length() > 0) {
                                                dialogueText.append("\n翻译:\n");
                                                for (int j = 0; j < translation.length(); j++) {
                                                    try {
                                                        JSONObject line = translation.getJSONObject(j);
                                                        String speaker = line.optString("speaker", "");
                                                        String text = line.optString("line", "");
                                                        dialogueText.append(speaker).append(": ").append(text).append("\n");
                                                    } catch (Exception e) {
                                                        Log.e(TAG, "Error parsing translation line at index " + j, e);
                                                    }
                                                }
                                            }
                                        } catch (Exception e) {
                                            Log.e(TAG, "Error parsing translation", e);
                                        }
                                    }
                                    
                                    itemContent.contextDialogue = dialogueText.toString();
                                } catch (Exception e) {
                                    Log.e(TAG, "Error parsing context dialogue", e);
                                }
                            }
                            
                            // 添加到物品列表
                            content.itemsList.add(itemContent);
                        } catch (Exception e) {
                            Log.e(TAG, "Error parsing JSON item at index " + i, e);
                        }
                    }
                } catch (Exception e) {
                    Log.e(TAG, "Error parsing list field", e);
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Error parsing JSON", e);
        }
    }
}