package com.example.springaialibaba.example;

import com.alibaba.cloud.ai.dashscope.api.DashScopeApi;
import com.alibaba.cloud.ai.dashscope.chat.DashScopeChatModel;
import com.alibaba.cloud.ai.dashscope.chat.DashScopeChatOptions;
import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.alibaba.cloud.ai.graph.exception.GraphRunnerException;
import org.springframework.ai.chat.messages.*;
import org.springframework.ai.chat.metadata.ChatResponseMetadata;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.content.Media;
import org.springframework.ai.image.ImageMessage;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.function.FunctionToolCallback;
import org.springframework.core.io.ClassPathResource;
import org.springframework.util.MimeTypeUtils;
import reactor.core.publisher.Flux;

import java.net.MalformedURLException;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * @author Gabriel
 * @version 1.0
 * @date 2026/2/10 14:20
 * @description: https://java2ai.com/docs/frameworks/agent-framework/tutorials/messages
 */
public class MessagesExample {

    // 创建 DashScope API 实例
    DashScopeApi dashScopeApi = DashScopeApi.builder()
            .apiKey(System.getenv("AI_DASHSCOPE_API_KEY"))
            .build();

    // 创建 ChatModel
    ChatModel chatModel = DashScopeChatModel.builder()
            .dashScopeApi(dashScopeApi)
            .build();

    public void simple()  {
        // 使用字符串直接调用
        /*使用文本提示的场景：
        有单个独立的请求
        不需要对话历史
        想要最小的代码复杂性*/
        String response2 = chatModel.call("写一首关于春天的俳句");

        // 与聊天模型一起使用
        /*使用消息提示的场景：
        管理多轮对话
        处理多模态内容（图像、音频、文件）
        包含系统指令
        消息类型*/
        SystemMessage systemMsg = new SystemMessage("你是一个有帮助的助手。");
        UserMessage userMsg = new UserMessage("你好，你好吗？");

        List<org.springframework.ai.chat.messages.Message> messages = List.of(systemMsg, userMsg);
        Prompt prompt = new Prompt(messages);
        ChatResponse response = chatModel.call(prompt);
        System.out.println(response.getResult().getOutput().getText());


// 详细的角色设定
        SystemMessage systemMsg2 = new SystemMessage("""
                你是一位资深的 Java 开发者，擅长 Web 框架。
                始终提供代码示例并解释你的推理。
                在解释中要简洁但透彻。
                """);

        List<org.springframework.ai.chat.messages.Message> messages2 = List.of(
                systemMsg,
                new UserMessage("如何创建 REST API？")
        );
        ChatResponse response3 = chatModel.call(new Prompt(messages2));


        // 手动创建 AI 消息（例如，用于对话历史）
        /*AssistantMessage 属性：
        text: 消息的文本内容
        metadata: 消息的元数据映射
        toolCalls: 模型进行的工具调用列表
        media: 媒体内容列表（如果有）*/
        AssistantMessage aiMsg = new AssistantMessage("我很乐意帮助你回答这个问题！");
        // 添加到对话历史
        List<org.springframework.ai.chat.messages.Message> messages3 = List.of(
                new SystemMessage("你是一个有帮助的助手"),
                new UserMessage("你能帮我吗？"),
                aiMsg,  // 插入，就像它来自模型一样
                new UserMessage("太好了！2+2 等于多少？")
        );

        ChatResponse response4 = chatModel.call(new Prompt(messages3));

    }

    //工具调用
    public void tool() {
        ChatResponse response = chatModel.call(new Prompt(new UserMessage("请计算 2+2")));
        AssistantMessage aiMessage = response.getResult().getOutput();

        if (aiMessage.hasToolCalls()) {
            for (AssistantMessage.ToolCall toolCall : aiMessage.getToolCalls()) {
                System.out.println("Tool: " + toolCall.name());
                System.out.println("Args: " + toolCall.arguments());
                System.out.println("ID: " + toolCall.id());
            }
        }

    }

    //Token 使用
    public void token()  {
        ChatResponse response = chatModel.call(new Prompt("你好！"));
        ChatResponseMetadata metadata = response.getMetadata();

        // 访问使用信息
        if (metadata != null && metadata.getUsage() != null) {
            System.out.println("Input tokens: " + metadata.getUsage().getPromptTokens());
            System.out.println("Output tokens: " + metadata.getUsage().getCompletionTokens());
            System.out.println("Total tokens: " + metadata.getUsage().getTotalTokens());
        }

    }


    //流式和块
    public void stream()  {

        Flux<ChatResponse> responseStream = chatModel.stream(new Prompt("你好"));

        StringBuilder fullResponse = new StringBuilder();
        responseStream.subscribe(
                chunk -> {
                    String content = chunk.getResult().getOutput().getText();
                    fullResponse.append(content);
                    System.out.print(content);
                }
        );
    }

    //对于支持工具调用的模型，AI 消息可以包含工具调用。工具消息用于将单个工具执行的结果传回模型
    public void toolCall()  {
        // 在模型进行工具调用后
        AssistantMessage aiMessage = AssistantMessage.builder()
                .content("")
                .toolCalls(List.of(
                        new AssistantMessage.ToolCall(
                                "call_123",
                                "tool",
                                "get_weather",
                                "{location: San Francisco}"
                        )
                ))
                .build();

        // 执行工具并创建结果消息
        String weatherResult = "晴朗，22°C";
        ToolResponseMessage toolMessage = ToolResponseMessage.builder()
                .responses(List.of(
                        new ToolResponseMessage.ToolResponse("call_123", "get_weather", weatherResult)
                ))
                .build();

        // 继续对话
        List<org.springframework.ai.chat.messages.Message> messages = List.of(
                new UserMessage("旧金山的天气怎么样？"),
                aiMessage, // 模型的工具调用
                toolMessage // 工具执行结果
        );
        ChatResponse response = chatModel.call(new Prompt(messages));


    }


    //图像输入  警告：并非所有模型都支持所有文件类型。请查看模型提供商的文档以了解支持的格式和大小限制。
    public void media() throws  MalformedURLException {
        // 从 URL
        UserMessage message = UserMessage.builder()
                .text("描述这张图片的内容。")
                .media(Media.builder()
                        .mimeType(MimeTypeUtils.IMAGE_JPEG)
                        .data(new URL("https://example.com/image.jpg"))
                        .build())
                .build();


        // 从本地文件
        UserMessage message2 = UserMessage.builder()
                .text("描述这张图片的内容。")
                .media(new Media(
                        MimeTypeUtils.IMAGE_JPEG,
                        new ClassPathResource("images/photo.jpg")
                ))
                .build();



        UserMessage message3 = UserMessage.builder()
                .text("描述这段视频的内容。")
                .media(Media.builder()
                        .mimeType(MimeTypeUtils.parseMimeType("video/mp4"))
                        .data(new URL("https://example.com/path/to/video.mp4"))
                        .build())
                .build();
    }


    public void calls()  {
        List<Message> conversationHistory = new ArrayList<>();

        // 第一轮对话
        conversationHistory.add(new UserMessage("你好！"));
        ChatResponse response1 = chatModel.call(new Prompt(conversationHistory));
        conversationHistory.add(response1.getResult().getOutput());

        // 第二轮对话
        conversationHistory.add(new UserMessage("你能帮我学习 Java 吗？"));
        ChatResponse response2 = chatModel.call(new Prompt(conversationHistory));
        conversationHistory.add(response2.getResult().getOutput());

        // 第三轮对话
        conversationHistory.add(new UserMessage("从哪里开始？"));
        ChatResponse response3 = chatModel.call(new Prompt(conversationHistory));
    }


    //其他
    public void other() throws GraphRunnerException {

        // UserMessage with builder
        UserMessage userMsg = UserMessage.builder()
                .text("你好，我想学习 Spring AI Alibaba")
                .metadata(Map.of("user_id", "user_123"))
                .build();

        // SystemMessage with builder
        SystemMessage systemMsg = SystemMessage.builder()
                .text("你是一个 Spring 框架专家")
                .metadata(Map.of("version", "1.0"))
                .build();

        // AssistantMessage with builder
        AssistantMessage assistantMsg = AssistantMessage.builder()
                .content("我很乐意帮助你学习 Spring AI Alibaba！")
                .build();


        // 复制消息
        UserMessage original = new UserMessage("原始消息");
        UserMessage copy = original.copy();

        // 使用 mutate 创建修改的副本
        UserMessage modified = original.mutate()
                .text("修改后的消息")
                .metadata(Map.of("modified", true))
                .build();


        //在 ReactAgent 中使用
        ReactAgent agent = ReactAgent.builder()
                .name("my_agent")
                .model(chatModel)
                .systemPrompt("你是一个有帮助的助手")
                .build();

        // 使用字符串
        AssistantMessage response1 = agent.call("你好");

        // 使用 UserMessage
        UserMessage userMsg2 = new UserMessage("帮我写一首诗");
        AssistantMessage response2 = agent.call(userMsg2);

        // 使用消息列表
        List<Message> messages = List.of(
                new UserMessage("我喜欢春天"),
                new UserMessage("写一首关于春天的诗")
        );
        AssistantMessage response3 = agent.call(messages);



    }



}
