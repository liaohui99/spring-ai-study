package com.example.springaialibaba.example;

import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.alibaba.cloud.ai.graph.agent.interceptor.ModelCallHandler;
import com.alibaba.cloud.ai.graph.agent.interceptor.ModelInterceptor;
import com.alibaba.cloud.ai.graph.agent.interceptor.ModelRequest;
import com.alibaba.cloud.ai.graph.agent.interceptor.ModelResponse;
import com.example.springaialibaba.tools.SearchTool;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.tool.function.FunctionToolCallback;

/**
 * @author Gabriel
 * @version 1.0
 * @date 2026/2/10 11:24
 * @description: TODO
 */
public class SystemPromptExample {

    ChatModel chatModel;

    public void systemPromptExample() {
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


    }


    //对于更详细的指令，使用 instruction 参数：
    public void instructionExample() {

        String instruction = """
                你是一个经验丰富的软件架构师。

                在回答问题时，请：
                1. 首先理解用户的核心需求
                2. 分析可能的技术方案
                3. 提供清晰的建议和理由
                4. 如果需要更多信息，主动询问

                保持专业、友好的语气。
                """;

        ReactAgent agent = ReactAgent.builder()
                .name("architect_agent")
                .model(chatModel)
                .instruction("你是一个专业的技术助手。请准确、简洁地回答问题。")
                .build();


    }





    //动态提示拦截器
    public void dynamicPromptInterceptorExample() {
        ReactAgent agent = ReactAgent.builder()
                .name("adaptive_agent")
                .model(chatModel)
                .interceptors(new DynamicPromptInterceptor())
                .build();

    }


    public static class DynamicPromptInterceptor extends ModelInterceptor {
        @Override
        public ModelResponse interceptModel(ModelRequest request, ModelCallHandler handler) {
            // 基于上下文构建动态 system prompt
            String userRole = (String) request.getContext().getOrDefault("user_role", "default");
            String dynamicPrompt = switch (userRole) {
                case "expert" -> """ 
                        你正在与技术专家对话。
                        - 使用专业术语
                        - 深入技术细节
                        """;
                case "beginner" -> """
                        "你正在与初学者对话。
                        - 使用简单语言
                        - 解释基础概念
                        """;
                default -> "你是一个专业的助手，保持友好和专业。";
            };

            SystemMessage enhancedSystemMessage;
            if (request.getSystemMessage() == null) {
                enhancedSystemMessage = new SystemMessage(dynamicPrompt);
            } else {
                enhancedSystemMessage = new SystemMessage(request.getSystemMessage().getText() + dynamicPrompt);
            }

            ModelRequest modified = ModelRequest.builder(request)
                    .systemMessage(enhancedSystemMessage)
                    .build();
            return handler.call(modified);
        }

        @Override
        public String getName() {
            return "DynamicPromptInterceptor";
        }
    }
}
