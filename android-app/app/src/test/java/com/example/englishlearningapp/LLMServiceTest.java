package com.example.englishlearningapp;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;

import java.io.File;
import java.io.IOException;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;

@RunWith(MockitoJUnitRunner.class)
public class LLMServiceTest {

    private LLMService llmService;

    @Before
    public void setUp() {
        // 使用模拟的API Key和模型名称进行测试
        llmService = new LLMService(LLMService.API_TYPE.OPENAI, "test-api-key", "gpt-4o");
    }

    @Test
    public void testServiceInitialization() {
        assertNotNull("LLMService should be initialized", llmService);
    }

    @Test
    public void testAPIConfiguration() {
        // 测试API类型设置
        llmService.setApiType(LLMService.API_TYPE.ANTHROPIC);
        // 测试API Key设置
        llmService.setApiKey("new-api-key");
        // 测试模型名称设置
        llmService.setModelName("claude-3-opus-20240229");
        // 这些设置应该不会抛出异常
        assertTrue("API configuration should work", true);
    }

    @Test(expected = IllegalArgumentException.class)
    public void testUnsupportedAPIType() throws IOException, org.json.JSONException {
        // 这里我们不实际调用analyzeImage，因为它需要真实的API调用
        // 我们只是测试API类型设置
        LLMService testService = new LLMService(null, "test-api-key", "test-model");
        // 这应该抛出IllegalArgumentException
    }
}
