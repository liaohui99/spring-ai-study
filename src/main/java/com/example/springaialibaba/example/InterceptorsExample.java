package com.example.springaialibaba.example;

import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.RunnableConfig;
import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.alibaba.cloud.ai.graph.agent.hook.AgentHook;
import com.alibaba.cloud.ai.graph.agent.hook.HookPosition;
import com.alibaba.cloud.ai.graph.agent.hook.HookPositions;
import com.alibaba.cloud.ai.graph.agent.hook.hip.HumanInTheLoopHook;
import com.alibaba.cloud.ai.graph.agent.hook.hip.ToolConfig;
import com.alibaba.cloud.ai.graph.agent.hook.messages.AgentCommand;
import com.alibaba.cloud.ai.graph.agent.hook.messages.MessagesModelHook;
import com.alibaba.cloud.ai.graph.agent.hook.messages.UpdatePolicy;
import com.alibaba.cloud.ai.graph.agent.hook.modelcalllimit.ModelCallLimitHook;
import com.alibaba.cloud.ai.graph.agent.interceptor.*;
import com.alibaba.cloud.ai.graph.checkpoint.savers.redis.RedisSaver;
import com.example.springaialibaba.tools.SearchTool;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.tool.function.FunctionToolCallback;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * @author Gabriel
 * @version 1.0
 * @date 2026/2/10 11:24
 * @description: TODO
 */
public class InterceptorsExample {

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
            .interceptors(new GuardrailInterceptor(), new ToolMonitoringInterceptor())
            .build();

    //HumanInTheLoopHook 人机协同示例
    public void humanInTheLoopHookExample() {

        // 创建 Human-in-the-Loop Hook
        HumanInTheLoopHook humanReviewHook = HumanInTheLoopHook.builder()
                .approvalOn("sendEmailTool", ToolConfig.builder().description("Please confirm sending the email.").build())
                .build();

        ReactAgent agent = ReactAgent.builder()
                .name("supervised_agent")
                .model(chatModel)
                //.tools(sendEmailTool, deleteDataTool)
                .hooks(humanReviewHook)
                //.saver(new RedisSaver())
                .build();

        //TodoListInterceptor.builder().build()
        //在执行工具之前强制执行一个规划步骤，以概述 Agent 将要采取的步骤。
    }



    /*
        常见用途：
        ModelInterceptor：内容安全、动态提示、日志记录、性能监控
        ToolInterceptor：错误重试、权限检查、结果缓存、审计日志
    */


    // ModelInterceptor - 内容安全检查
    class GuardrailInterceptor extends ModelInterceptor {
        @Override
        public ModelResponse interceptModel(ModelRequest request, ModelCallHandler handler) {
            // 前置：检查输入
            if (containsSensitiveContent(request.getMessages())) {
                return ModelResponse.of(AssistantMessage.builder().content("检测到不适当的内容").build());
            }
            // 执行调用
            ModelResponse response = handler.call(request);

            // 后置：检查输出
            return sanitizeIfNeeded(response);
        }

        private ModelResponse sanitizeIfNeeded(ModelResponse response) {
            /*if (containsSensitiveContent(response.getMessage())) {
                return ModelResponse.of(AssistantMessage.builder().content("检测到不appropriate的内容").build());
            }*/
            return response;
        }

        private boolean containsSensitiveContent(List<Message> messages) {
            for (Message message : messages) {
                if (message instanceof UserMessage) {
                    UserMessage userMessage = (UserMessage) message;
                    if (userMessage.getText().contains("违规")) {
                        return true;
                    }
                }
            }
            return false;
        }

        @Override
        public String getName() {
            return null;
        }
    }

    // ToolInterceptor - 监控和错误处理
    class ToolMonitoringInterceptor extends ToolInterceptor {
        @Override
        public ToolCallResponse interceptToolCall(ToolCallRequest request, ToolCallHandler handler) {
            long startTime = System.currentTimeMillis();
            try {
                ToolCallResponse response = handler.call(request);
                //logSuccess(request, System.currentTimeMillis() - startTime);
                return response;
            } catch (Exception e) {
                //logError(request, e, System.currentTimeMillis() - startTime);
                return ToolCallResponse.error(request.getToolCallId(), "工具执行遇到问题，请稍后重试", e.getMessage());
            }
        }

        @Override
        public String getName() {
            return null;
        }
    }

    // 创建一个模型拦截器，根据对话长度调整系统提示
    class StateAwarePromptInterceptor extends ModelInterceptor {
        @Override
        public ModelResponse interceptModel(ModelRequest request, ModelCallHandler handler) {
            List<Message> messages = request.getMessages();
            int messageCount = messages.size();

            // 基础提示
            String basePrompt = "你是一个有用的助手。";

            // 根据消息数量调整提示
            if (messageCount > 10) {
                basePrompt += "这是一个长对话 - 请尽量保持精准简捷。";
            }

            // 更新系统消息（参考 TodoListInterceptor 的实现方式）
            SystemMessage enhancedSystemMessage;
            if (request.getSystemMessage() == null) {
                enhancedSystemMessage = new SystemMessage(basePrompt);
            } else {
                enhancedSystemMessage = new SystemMessage(
                        request.getSystemMessage().getText()  + basePrompt
                );
            }

            // 创建增强的请求
            ModelRequest enhancedRequest = ModelRequest.builder(request)
                    .systemMessage(enhancedSystemMessage)
                    .build();

            // 调用处理器
            return handler.call(enhancedRequest);
        }

        @Override
        public String getName() {
            return "StateAwarePromptInterceptor";
        }
    }

    // 从长期记忆加载用户偏好
    /*class PersonalizedPromptInterceptor extends ModelInterceptor {
        //private final UserPreferenceStore store;

        public PersonalizedPromptInterceptor(UserPreferenceStore store) {
            this.store = store;
        }

        @Override
        public ModelResponse interceptModel(ModelRequest request, ModelCallHandler handler) {
             // 从运行时上下文获取用户ID
            String userId = getUserIdFromContext(request);

            // 从存储加载用户偏好
            UserPreferences prefs = store.getPreferences(userId);

            // 构建个性化提示
            String personalizedPrompt = buildPersonalizedPrompt(prefs);

            // 更新系统消息（参考 TodoListInterceptor 的实现方式）
            SystemMessage enhancedSystemMessage;
            if (request.getSystemMessage() == null) {
                enhancedSystemMessage = new SystemMessage(personalizedPrompt);
            } else {
                enhancedSystemMessage = new SystemMessage(
                        request.getSystemMessage().getText() + "

                        " + personalizedPrompt
                );
            }

            // 创建增强的请求
            ModelRequest enhancedRequest = ModelRequest.builder(request)
                    .systemMessage(enhancedSystemMessage)
                    .build();

            // 调用处理器
            return handler.call(enhancedRequest);
        }

        private String getUserIdFromContext(ModelRequest request) {
            // 相当于是从 RunnableConfig 中读取提取用户ID，所以agent调用时要设置 user-id
            return request.getContext().get("user-id"); // 简化示例
        }

        private String buildPersonalizedPrompt(UserPreferences prefs) {
            StringBuilder prompt = new StringBuilder("你是一个有用的助手。");

            if (prefs.getCommunicationStyle() != null) {
                prompt.append("沟通风格：").append(prefs.getCommunicationStyle());
            }

            if (prefs.getLanguage() != null) {
                prompt.append("使用语言：").append(prefs.getLanguage());
            }

            if (!prefs.getInterests().isEmpty()) {
                prompt.append("用户兴趣：").append(String.join(", ", prefs.getInterests()));
            }

            return prompt.toString();
        }

        @Override
        public String getName() {
            return "PersonalizedPromptInterceptor";
        }
    }*/


}
