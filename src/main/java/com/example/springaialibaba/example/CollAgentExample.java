package com.example.springaialibaba.example;

import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.RunnableConfig;
import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.alibaba.cloud.ai.graph.agent.interceptor.ModelCallHandler;
import com.alibaba.cloud.ai.graph.agent.interceptor.ModelInterceptor;
import com.alibaba.cloud.ai.graph.agent.interceptor.ModelRequest;
import com.alibaba.cloud.ai.graph.agent.interceptor.ModelResponse;
import com.alibaba.cloud.ai.graph.checkpoint.savers.MemorySaver;
import com.alibaba.cloud.ai.graph.exception.GraphRunnerException;
import com.example.springaialibaba.tools.SearchTool;
import lombok.Data;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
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
public class CollAgentExample {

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


    //使用 call 方法获取最终响应：
    public void call() throws GraphRunnerException {
        AssistantMessage response = agent.call("杭州的天气怎么样？");
        System.out.println(response.getText());

        // UserMessage 输入
        UserMessage userMessage = new UserMessage("帮我分析这个问题");
        AssistantMessage responseUser = agent.call(userMessage);


        // 多个消息
        List<Message> messages = List.of(
                new UserMessage("我想了解 Java 多线程"),
                new UserMessage("特别是线程池的使用")
        );
        AssistantMessage responseList = agent.call(messages);

    }

    //使用 invoke 方法获取完整的执行状态：
    public void invoke() throws GraphRunnerException {
        Optional<OverAllState> result = agent.invoke("杭州的天气怎么样？");
        if (result.isPresent()) {
            OverAllState state = result.get();

            // 访问消息历史
            Optional<Object> messages = state.value("messages");
            List<Message> messageList = (List<Message>) messages.get();

            // 访问自定义状态
            Optional<Object> customData = state.value("custom_key");

            System.out.println("完整状态：" + state);

        }


    }


    //使用 RunnableConfig 传递配置
    public void invokeWithConfig() throws GraphRunnerException {
        String threadId = "thread_123";
        RunnableConfig runnableConfig = RunnableConfig.builder()
                .threadId(threadId)
                .addMetadata("key", "value")
                .build();
        AssistantMessage response = agent.call("你的问题", runnableConfig);


    }

    //outputType
    public void outputType() throws GraphRunnerException {

        @Data
        class PoemOutput {
            private String title;
            private String content;
            private String style;
        }

        ReactAgent agent = ReactAgent.builder()
                .name("poem_agent")
                .model(chatModel)
                .outputType(PoemOutput.class)
                .saver(new MemorySaver())
                .build();
        AssistantMessage response = agent.call("写一首关于春天的诗");
        // 输出会遵循 PoemOutput 的结构
        System.out.println(response.getText());


    }



}
