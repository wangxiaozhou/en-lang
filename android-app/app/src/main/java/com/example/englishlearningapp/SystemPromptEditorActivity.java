package com.example.englishlearningapp;

import androidx.appcompat.app.AppCompatActivity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

public class SystemPromptEditorActivity extends AppCompatActivity {

    private EditText systemPromptEditText;
    private Button saveButton;
    private Button cancelButton;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_system_prompt_editor);

        systemPromptEditText = findViewById(R.id.systemPromptEditorEditText);
        saveButton = findViewById(R.id.saveButton);
        cancelButton = findViewById(R.id.cancelButton);

        // 获取传递过来的系统提示词
        String currentPrompt = getIntent().getStringExtra("currentPrompt");
        if (currentPrompt != null) {
            systemPromptEditText.setText(currentPrompt);
        }

        // 保存按钮点击事件
        saveButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String newPrompt = systemPromptEditText.getText().toString();
                Intent resultIntent = new Intent();
                resultIntent.putExtra("newPrompt", newPrompt);
                setResult(RESULT_OK, resultIntent);
                finish();
            }
        });

        // 取消按钮点击事件
        cancelButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
    }
}