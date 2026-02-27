package com.example.springaialibaba.config;

import com.alibaba.cloud.ai.dashscope.api.DashScopeApi;
import com.alibaba.cloud.ai.dashscope.chat.DashScopeChatModel;
import com.alibaba.cloud.ai.dashscope.chat.DashScopeChatOptions;
import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.alibaba.cloud.ai.graph.checkpoint.savers.MemorySaver;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.InMemoryChatMemoryRepository;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * @author Gabriel
 * @version 1.0
 * @date 2026/2/9 17:06
 * @description: TODO
 */
@Configuration
@RequiredArgsConstructor
public class LLMConfig {

    private final ApplicationConfig applicationConfig;


    @Bean
    public ReactAgent reactAgent(ChatModel chatModel) {
        // 创建 Agent
        return ReactAgent.builder()
                .name("weather_agent")
                .model(chatModel)
                .saver(new MemorySaver())
                .instruction("You are a helpful weather forecast assistant.")
                .build();
    }

    @Bean
    public ReactAgent toolsReactAgent(ChatModel chatModel,
                                      List<ToolCallback> toolCallbacks
    ) {
        // 创建 Agent
        return ReactAgent.builder()
                .name("weather_agent")
                .model(chatModel)
                .tools(toolCallbacks)
                .saver(new MemorySaver())
                .interceptors(new ToolErrorInterceptor())
                .instruction("You are a helpful weather forecast assistant.")
                .build();
    }


    //@Bean
    public ChatModel myDashScopeChatModel() {
        DashScopeApi dashScopeApi = DashScopeApi.builder()
                .apiKey(applicationConfig.getApiKey())
                .build();

        return DashScopeChatModel.builder()
                .dashScopeApi(dashScopeApi)
                .defaultOptions(DashScopeChatOptions.builder()
                        // Note: model must be set when use options build.
                        .withModel(DashScopeChatModel.DEFAULT_MODEL_NAME)
                        .withTemperature(0.7)    // 控制随机性
                        .withMaxToken(2000)      // 最大输出长度
                        .withTopP(0.9)           // 核采样参数
                        .withTemperature(0.5)   // 随机性
                        .build())
                .build();

    }


    @Bean
    public ChatClient.Builder chatClientBuilder(ChatModel chatModel) {
        return ChatClient.builder(chatModel);
    }

}
