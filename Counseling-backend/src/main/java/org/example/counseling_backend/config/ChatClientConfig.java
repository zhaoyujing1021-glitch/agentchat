package org.example.counseling_backend.config;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Configuration
public class ChatClientConfig {
    // 启动时把实际生效的 AI 配置打印出来，方便确认 base-url 没被环境变量改回去
    @Value("${spring.ai.openai.base-url:未配置}")
    private String baseUrl;
    @Value("${spring.ai.openai.chat.options.model:未配置}")
    private String model;
    @Value("${spring.ai.openai.api-key:}")
    private String apiKey;

    @PostConstruct
    void logAiConfig() {
        log.info("AI 配置: base-url={}, model={}", baseUrl, model);
        // 注意：Spring Boot 不会回写配置文件。如果这里仍是占位符，
        // 说明真实 Key 没有写到 src/main/resources/application-secret.yml（例如只改了 target/classes 里的副本）。
        if (apiKey == null || apiKey.isBlank() || !apiKey.startsWith("sk-") || apiKey.contains("请把")) {
            log.warn("【AI Key 未配置】api-key 当前为「{}」。解决方式二选一："
                + "① 把真实 Key 写进 src/main/resources/application-secret.yml 的 api-key 行；"
                + "② 设置环境变量 DEEPSEEK_API_KEY。改完重新编译/重启。",
                apiKey);
        } else {
            log.info("AI api-key 已配置: {}****（长度 {}，来源可能是文件或环境变量 DEEPSEEK_API_KEY）",
                apiKey.substring(0, Math.min(6, apiKey.length())), apiKey.length());
        }
    }

    @Bean
    public ChatMemory chatMemory() {
        return MessageWindowChatMemory.builder()
                .maxMessages(30) // 保留最新30条消息
                .build();
    }

    @Bean("open-ai")
    public ChatClient openAiChatClient(OpenAiChatModel openAiChatModel) {
        return ChatClient.builder(openAiChatModel)
                .defaultAdvisors(MessageChatMemoryAdvisor.builder(chatMemory()).build())
                .defaultSystem("你是一个专业的心理疏导师，温和耐心，善于倾听，能够提供专业的心理支持和建议").build();
    }
}
