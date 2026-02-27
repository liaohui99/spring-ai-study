package com.example.springaialibaba.example;

import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.RunnableConfig;
import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.alibaba.cloud.ai.graph.agent.hook.AgentHook;
import com.alibaba.cloud.ai.graph.agent.hook.HookPosition;
import com.alibaba.cloud.ai.graph.agent.hook.HookPositions;
import com.alibaba.cloud.ai.graph.agent.hook.ModelHook;
import com.alibaba.cloud.ai.graph.agent.hook.messages.AgentCommand;
import com.alibaba.cloud.ai.graph.agent.hook.messages.MessagesModelHook;
import com.alibaba.cloud.ai.graph.agent.hook.messages.UpdatePolicy;
import com.alibaba.cloud.ai.graph.agent.hook.modelcalllimit.ModelCallLimitHook;
import com.alibaba.cloud.ai.graph.agent.interceptor.*;
import com.alibaba.cloud.ai.graph.checkpoint.savers.MemorySaver;
import com.alibaba.cloud.ai.graph.exception.GraphRunnerException;
import com.example.springaialibaba.tools.SearchTool;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.tool.function.FunctionToolCallback;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * @author Gabriel
 * @version 1.0
 * @date 2026/2/10 11:24
 * @description: TODO
 */
public class HookExample {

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
            .hooks(new MessageTrimmingHook(),
                    new LoggingHook(),
                    //new CustomStopConditionHook(),//自定义停止条件：基于状态判断是否继续
                    ModelCallLimitHook.builder().runLimit(5).build())  // 使用 ModelCallLimitHook 限制模型调用次数,限制最多调用 5 次
            .build();

    public void messageSummarization() throws GraphRunnerException {
        // 使用
        ChatModel summaryModel = chatModel;// ... 用于总结的模型（可以是更便宜的模型）
        MessageSummarizationHook summarizationHook = new MessageSummarizationHook(
                summaryModel,
                4000,  // 在 4000 tokens 时触发总结
                20     // 总结后保留最后 20 条消息
        );

        ReactAgent agent = ReactAgent.builder()
                .name("my_agent")
                .model(chatModel)
                .hooks(summarizationHook)
                .saver(new MemorySaver())
                .build();

        RunnableConfig config = RunnableConfig.builder()
                .threadId("1")
                .build();

        agent.call("你好，我叫 bob", config);
        agent.call("写一首关于猫的短诗", config);
        agent.call("现在对狗做同样的事情", config);
        AssistantMessage finalResponse = agent.call("我叫什么名字？", config);

        System.out.println(finalResponse.getText());
        // 输出：你的名字是 Bob！


    }


/*
    常见用途：
    ModelInterceptor：内容安全、动态提示、日志记录、性能监控
    ToolInterceptor：错误重试、权限检查、结果缓存、审计日志
*/


/*
    BEFORE_AGENT / AFTER_AGENT：Agent 整体执行前后
    BEFORE_MODEL / AFTER_MODEL：Agent Loop 循环过程中，每次模型调用前后
*/

    // 1. AgentHook - 在 Agent 开始/结束时执行，每次Agent调用只会运行一次
    @HookPositions({HookPosition.BEFORE_AGENT, HookPosition.AFTER_AGENT})
    class LoggingHook extends AgentHook {
        @Override
        public String getName() {
            return "logging";
        }

        @Override
        public CompletableFuture<Map<String, Object>> beforeAgent(OverAllState state, RunnableConfig config) {
            System.out.println("Agent 开始执行");
            return CompletableFuture.completedFuture(Map.of());
        }

        @Override
        public CompletableFuture<Map<String, Object>> afterAgent(OverAllState state, RunnableConfig config) {
            System.out.println("Agent 执行完成");
            return CompletableFuture.completedFuture(Map.of());
        }
    }

    // 2. MessagesModelHook - 在模型调用前后执行（例如：消息修剪），专门用于操作消息列表，使用更简单，更推荐。区别于AgentHook，MessagesModelHook在一次agent调用中可能会调用多次，也就是每次 reasoning-acting 迭代都会执行
    @HookPositions({HookPosition.BEFORE_MODEL})
    class MessageTrimmingHook extends MessagesModelHook {
        private static final int MAX_MESSAGES = 10;

        @Override
        public String getName() {
            return "message_trimming";
        }

        @Override
        public AgentCommand beforeModel(List<Message> previousMessages, RunnableConfig config) {
            if (previousMessages.size() > MAX_MESSAGES) {
                // 只保留最后 MAX_MESSAGES 条消息
                List<Message> trimmedMessages = previousMessages.subList(
                        previousMessages.size() - MAX_MESSAGES,
                        previousMessages.size()
                );
                return new AgentCommand(trimmedMessages, UpdatePolicy.REPLACE);
            }
            // 消息数量未超过限制，直接返回原消息列表
            return new AgentCommand(previousMessages);
        }

        @Override
        public AgentCommand afterModel(List<Message> previousMessages, RunnableConfig config) {
            // 删除所有消息，返回空列表
            return new AgentCommand(new ArrayList<>(), UpdatePolicy.REPLACE);
        }
    }

    // 自定义停止条件：基于状态判断是否继续
    @HookPositions({HookPosition.BEFORE_MODEL})
    class CustomStopConditionHook extends ModelHook {

        @Override
        public String getName() {
            return "custom_stop_condition";
        }

        @Override
        public CompletableFuture<Map<String, Object>> beforeModel(OverAllState state, RunnableConfig config) {
            // 检查是否找到答案，展示使用 OverAllState
            boolean answerFound = (Boolean) state.value("answer_found").orElse(false);
            // 检查错误次数，展示使用 RunnableConfig
            int errorCount = (Integer) config.context().get("error_count");

            // 找到答案或错误过多时停止
            if (answerFound || errorCount > 3) {
                List<Message> messages = new ArrayList<>();
                messages.add(new AssistantMessage(
                        answerFound ? "已找到答案，Agent 执行完成。"
                                : "错误次数过多 (" + errorCount + ")，Agent 执行终止。"
                ));
                // the messages will be appended to the original message list context.
                return CompletableFuture.completedFuture(Map.of("messages", messages));
            }

            return CompletableFuture.completedFuture(Map.of());
        }

    }


    @HookPositions({HookPosition.AFTER_MODEL})
    public class DeleteOldMessagesHook extends MessagesModelHook {

        @Override
        public String getName() {
            return "delete_old_messages";
        }

        @Override
        public AgentCommand afterModel(List<Message> previousMessages, RunnableConfig config) {
            if (previousMessages.size() > 2) {
                // 删除最早的两条消息，只保留剩余的消息
                List<Message> remainingMessages = previousMessages.subList(2, previousMessages.size());
                return new AgentCommand(remainingMessages, UpdatePolicy.REPLACE);
            }

            return new AgentCommand(previousMessages);
        }
    }


    @HookPositions({HookPosition.BEFORE_MODEL})
    public class MessageSummarizationHook extends MessagesModelHook {

        private final ChatModel summaryModel;
        private final int maxTokensBeforeSummary;
        private final int messagesToKeep;

        public MessageSummarizationHook(
                ChatModel summaryModel,
                int maxTokensBeforeSummary,
                int messagesToKeep
        ) {
            this.summaryModel = summaryModel;
            this.maxTokensBeforeSummary = maxTokensBeforeSummary;
            this.messagesToKeep = messagesToKeep;
        }

        @Override
        public String getName() {
            return "message_summarization";
        }

        @Override
        public AgentCommand beforeModel(List<Message> previousMessages, RunnableConfig config) {
            // 估算 token 数量（简化版）
            int estimatedTokens = previousMessages.stream()
                    .mapToInt(m -> m.getText().length() / 4)
                    .sum();

            if (estimatedTokens < maxTokensBeforeSummary) {
                return new AgentCommand(previousMessages);
            }

            // 需要总结
            int messagesToSummarize = previousMessages.size() - messagesToKeep;
            if (messagesToSummarize <= 0) {
                return new AgentCommand(previousMessages);
            }

            List<Message> oldMessages = previousMessages.subList(0, messagesToSummarize);
            List<Message> recentMessages = previousMessages.subList(messagesToSummarize, previousMessages.size());

            // 生成摘要
            String summary = generateSummary(oldMessages);

            // 创建摘要消息
            SystemMessage summaryMessage = new SystemMessage(
                    "## 之前对话摘要:" + summary
            );

            // 构建新的消息列表：摘要消息 + 保留的最近消息
            List<Message> newMessages = new ArrayList<>();
            newMessages.add(summaryMessage);
            newMessages.addAll(recentMessages);

            // 使用 REPLACE 策略替换消息列表
            return new AgentCommand(newMessages, UpdatePolicy.REPLACE);
        }

        private String generateSummary(List<Message> messages) {
            StringBuilder conversation = new StringBuilder();
            for (Message msg : messages) {
                conversation.append(msg.getMessageType())
                        .append(": ")
                        .append(msg.getText())
                        .append("");
            }

            String summaryPrompt = "请简要总结以下对话:" + conversation;

            ChatResponse response = summaryModel.call(
                    new Prompt(new UserMessage(summaryPrompt))
            );

            return response.getResult().getOutput().getText();
        }
    }

    public class DynamicPromptInterceptor extends ModelInterceptor {

        @Override
        public ModelResponse interceptModel(ModelRequest request, ModelCallHandler handler) {
            // 从上下文中获取用户名
            Map<String, Object> context = request.getContext();
            String userName = (String) context.get("user_name");

            // 创建动态系统提示
            String systemPrompt = "你是一个有帮助的助手。称呼用户为 " + userName + "。";

            // 创建修改后的请求（示例），实际使用中需要根据具体 API 进行调整
            SystemMessage enhancedSystemMessage;
            if (request.getSystemMessage() == null) {
                enhancedSystemMessage = new SystemMessage(systemPrompt);
            } else {
                enhancedSystemMessage = new SystemMessage(request.getSystemMessage().getText()  + systemPrompt);
            }

            // Create enhanced request
            ModelRequest enhancedRequest = ModelRequest.builder(request)
                    .systemMessage(enhancedSystemMessage)
                    .build();

            return handler.call(enhancedRequest);
        }

        @Override
        public String getName() {
            return "DynamicPromptInterceptor";
        }
    }

    @HookPositions({HookPosition.BEFORE_MODEL})
    public class TrimMessagesHook extends MessagesModelHook {

        @Override
        public String getName() {
            return "trim_messages";
        }

        @Override
        public AgentCommand beforeModel(List<Message> previousMessages, RunnableConfig config) {
            if (previousMessages.size() <= 3) {
                return new AgentCommand(previousMessages); // 无需更改
            }

            // 保留第一条和最后几条消息
            Message firstMsg = previousMessages.get(0);
            List<Message> recentMessages = previousMessages.subList(
                    previousMessages.size() - 3,
                    previousMessages.size()
            );

            List<Message> trimmedMessages = new ArrayList<>();
            trimmedMessages.add(firstMsg);
            trimmedMessages.addAll(recentMessages);

            // 使用 REPLACE 策略替换消息列表，只保留需要的消息
            return new AgentCommand(trimmedMessages, UpdatePolicy.REPLACE);
        }
    }


    @HookPositions({HookPosition.AFTER_MODEL})
    public class ValidateResponseHook extends MessagesModelHook {

        private static final List<String> STOP_WORDS =
                List.of("password", "secret", "api_key");

        @Override
        public String getName() {
            return "validate_response";
        }

        @Override
        public AgentCommand afterModel(List<Message> previousMessages, RunnableConfig config) {
            if (previousMessages.isEmpty()) {
                return new AgentCommand(previousMessages);
            }

            Message lastMessage = previousMessages.get(previousMessages.size() - 1);
            String content = lastMessage.getText();

            // 检查是否包含敏感词
            for (String stopWord : STOP_WORDS) {
                if (content.toLowerCase().contains(stopWord)) {
                    // 移除包含敏感词的消息，替换为安全消息
                    List<Message> filtered = new ArrayList<>(
                            previousMessages.subList(0, previousMessages.size() - 1)
                    );
                    filtered.add(new AssistantMessage("抱歉，我无法提供该信息。"));
                    return new AgentCommand(filtered, UpdatePolicy.REPLACE);
                }
            }

            return new AgentCommand(previousMessages);
        }
    }



}
