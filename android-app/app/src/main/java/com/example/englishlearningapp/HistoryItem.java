package com.example.englishlearningapp;

public class HistoryItem {

    private int id;
    private String question;
    private String response;
    private long timestamp;
    private String screenshotPath;
    private String audioPath;

    public HistoryItem(int id, String question, String response, long timestamp, String screenshotPath, String audioPath) {
        this.id = id;
        this.question = question;
        this.response = response;
        this.timestamp = timestamp;
        this.screenshotPath = screenshotPath;
        this.audioPath = audioPath;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getQuestion() {
        return question;
    }

    public void setQuestion(String question) {
        this.question = question;
    }

    public String getResponse() {
        return response;
    }

    public void setResponse(String response) {
        this.response = response;
    }

    public long getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(long timestamp) {
        this.timestamp = timestamp;
    }

    public String getScreenshotPath() {
        return screenshotPath;
    }

    public void setScreenshotPath(String screenshotPath) {
        this.screenshotPath = screenshotPath;
    }

    public String getAudioPath() {
        return audioPath;
    }

    public void setAudioPath(String audioPath) {
        this.audioPath = audioPath;
    }
}