package com.example.springaialibaba.example;

import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.RunnableConfig;
import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.alibaba.cloud.ai.graph.checkpoint.savers.MemorySaver;
import com.alibaba.cloud.ai.graph.checkpoint.savers.redis.RedisSaver;
import com.alibaba.cloud.ai.graph.exception.GraphRunnerException;
import com.example.springaialibaba.tools.SearchTool;
import lombok.Data;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.tool.function.FunctionToolCallback;

import java.util.List;
import java.util.Optional;

/**
 * @author Gabriel
 * @version 1.0
 * @date 2026/2/10 11:24
 * @description: TODO
 */
public class MemoryExample {

    ChatModel chatModel;

    FunctionToolCallback<String, String> toolCallback = FunctionToolCallback.builder("get_time", new SearchTool())
            .description("Obtain the current time")
            .inputType(String.class)
            .build();

    ReactAgent agent = ReactAgent.builder()
            .name("my_agent")
            .model(chatModel)
            .systemPrompt("你是一个专业的技术助手。请准确、简洁地回答问题。")
            .tools(toolCallback)
            .build();


    //Agent 通过状态自动维护对话历史。使用 MemorySaver 配置持久化存储。
    public void memorySaver() throws GraphRunnerException {
        // 配置内存存储
        ReactAgent agent = ReactAgent.builder()
                .name("chat_agent")
                .model(chatModel)
                .saver(new MemorySaver())
                .build();

        // 使用 thread_id 维护对话上下文
        RunnableConfig config = RunnableConfig.builder()
                .threadId("user_123")
                .build();

        agent.call("我叫张三", config);
        agent.call("我叫什么名字？", config);  // 输出: "你叫张三"

    }



    //redis
    public void redisSaver() throws GraphRunnerException {

/*
        // 配置持久化存储
        RedisSaver redisSaver = new RedisSaver(redissonClient);

        // 创建带有持久化记忆的 Agent
        ReactAgent agent = ReactAgent.builder()
                .name("my_agent")
                .model(chatModel)
                .tools(saveUserInfoTool, getUserInfoTool)
                .saver(redisSaver)
                .build();

        // 第一个会话：保存用户信息
        RunnableConfig config1 = RunnableConfig.builder()
                .threadId("session_1")
                .build();

        agent.call("Save user: userid: abc123, name: Foo, age: 25, email: foo@example.com", config1);

        // 第二个会话：获取用户信息
        RunnableConfig config2 = RunnableConfig.builder()
                .threadId("session_2")
                .build();

        agent.call("Get user info for user with id 'abc123'", config2);*/
        // 输出：Here is the user info for user with ID "abc123":
        // - Name: Foo
        // - Age: 25
        // - Email: foo@example.com

    }



    

}
