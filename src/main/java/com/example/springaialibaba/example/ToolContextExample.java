package com.example.springaialibaba.example;

import com.alibaba.cloud.ai.dashscope.api.DashScopeApi;
import com.alibaba.cloud.ai.dashscope.chat.DashScopeChatModel;
import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.RunnableConfig;
import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.alibaba.cloud.ai.graph.exception.GraphRunnerException;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.support.ToolCallbacks;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.ai.tool.function.FunctionToolCallback;
import org.springframework.ai.tool.method.MethodToolCallback;
import org.springframework.ai.tool.support.ToolDefinitions;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.util.ReflectionUtils;

import java.lang.reflect.Method;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;

/**
 * @author Gabriel
 * @version 1.0
 * @date 2026/2/10 14:20
 * @description: TODO
 */
public class ToolContextExample {

    // 创建 DashScope API 实例
    DashScopeApi dashScopeApi = DashScopeApi.builder()
            .apiKey(System.getenv("BAI_LIAN_API_KEY"))
            .build();

    // 创建 ChatModel
    ChatModel chatModel = DashScopeChatModel.builder()
            .dashScopeApi(dashScopeApi)
            .build();

    public static void main(String[] args) throws GraphRunnerException {
        new ToolContextExample().callTools();
    }

    public void callTools() throws GraphRunnerException {

        ToolCallback accountTool = FunctionToolCallback
                .builder("get_account_info", new AccountInfoTool())
                .description("Get the current user's account information")
                .inputType(String.class)
                .build();

        // 在 ReactAgent 中使用
        ReactAgent agent = ReactAgent.builder()
                .name("financial_assistant")
                .model(chatModel)
                .tools(accountTool)
                .systemPrompt("You are a financial assistant.")
                .build();

        // 调用时传递上下文
        // 注意：需要通过适当的方式传递上下文数据
        //RunnableConfig config = RunnableConfig.builder().addMetadata("user_id", "1").build();
        RunnableConfig config = RunnableConfig.builder().addMetadata("user_id", "user123").build();
        AssistantMessage awser = agent.call("我还有多少钱", config);
        System.out.println(awser.getText());

    }

    class AccountInfoTool implements BiFunction<String, ToolContext, String> {

        private static final Map<String, Map<String, Object>> USER_DATABASE = Map.of(
                "user123", Map.of(
                        "name", "Alice Johnson",
                        "account_type", "Premium",
                        "balance", 5000,
                        "email", "alice@example.com"
                ),
                "user456", Map.of(
                        "name", "Bob Smith",
                        "account_type", "Standard",
                        "balance", 1200,
                        "email", "bob@example.com"
                )
        );

        @Override
        public String apply(String query, ToolContext toolContext) {
            // 在agent调用时设置 user_id，在工具中可以拿到参数
            // RunnableConfig config = RunnableConfig.builder().addMetadata("user_id", "1");
            // agent.call("", config);
           /* RunnableConfig config = (RunnableConfig) toolContext.getContext().get("config");
            String userId = (String) config.metadata("user_id").orElse(null);
*/

            String userId = (String) toolContext.getContext().get("user_id");

            if (userId == null) {
                return "User ID not provided";
            }

            Map<String, Object> user = USER_DATABASE.get(userId);
            if (user != null) {
                return String.format(
                        """
                                "Account holder: %s
                                Type: %s
                                Balance: $%d
                                """,
                        user.get("name"),
                        user.get("account_type"),
                        user.get("balance")
                );
            }

            return "User not found";
        }
    }


}
