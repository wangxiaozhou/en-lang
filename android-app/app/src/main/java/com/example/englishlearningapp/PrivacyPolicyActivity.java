package com.example.englishlearningapp;

import androidx.appcompat.app.AppCompatActivity;
import android.os.Bundle;
import android.widget.TextView;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;

public class PrivacyPolicyActivity extends AppCompatActivity {

    private TextView privacyPolicyTextView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_privacy_policy);

        privacyPolicyTextView = findViewById(R.id.privacyPolicyTextView);
        loadPrivacyPolicy();
    }

    private void loadPrivacyPolicy() {
        StringBuilder content = new StringBuilder();
        try {
            InputStream inputStream = getResources().openRawResource(R.raw.privacy_policy);
            BufferedReader reader = new BufferedReader(new InputStreamReader(inputStream));
            String line;
            while ((line = reader.readLine()) != null) {
                content.append(line).append("\n");
            }
            reader.close();
            privacyPolicyTextView.setText(content.toString());
        } catch (IOException e) {
            e.printStackTrace();
            privacyPolicyTextView.setText("无法加载隐私政策");
        }
    }
}