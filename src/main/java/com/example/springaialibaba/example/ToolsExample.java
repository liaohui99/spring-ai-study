package com.example.springaialibaba.example;

import com.alibaba.cloud.ai.dashscope.api.DashScopeApi;
import com.alibaba.cloud.ai.dashscope.chat.DashScopeChatModel;
import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.RunnableConfig;
import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.alibaba.cloud.ai.graph.checkpoint.savers.MemorySaver;
import com.example.springaialibaba.tools.WeatherTool;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.support.ToolCallbacks;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.ai.tool.function.FunctionToolCallback;
import org.springframework.ai.tool.method.MethodToolCallback;
import org.springframework.ai.tool.resolution.StaticToolCallbackResolver;
import org.springframework.ai.tool.support.ToolDefinitions;
import org.springframework.ai.vectorstore.SearchRequest;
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
public class ToolsExample {

    // 创建 DashScope API 实例
    DashScopeApi dashScopeApi = DashScopeApi.builder()
            .apiKey(System.getenv("AI_DASHSCOPE_API_KEY"))
            .build();

    // 创建 ChatModel
    ChatModel chatModel = DashScopeChatModel.builder()
            .dashScopeApi(dashScopeApi)
            .build();

    public void callTools() {
        String response = ChatClient.create(chatModel)
                .prompt("What day is tomorrow?")
                .tools(new DateTimeTools())
                .call()
                .content();


    }

    //添加工具到 ChatClient：
    public void callTools2() {
        //使用编程规范方法时，你可以将 FunctionToolCallback 实例传递给 ChatClient 的 toolCallbacks() 方法。该工具仅对添加到的特定聊天请求可用。
        ToolCallback[] toolCallback = ToolCallbacks.from(new DateTimeTools());

        ChatClient chatClient = ChatClient.builder(chatModel)
                .defaultToolCallbacks(toolCallback)
                .build();

        ChatClient.create(chatModel)
                .prompt("What's the weather like in Copenhagen?")
                .toolCallbacks(toolCallback)
                .call()
                .content();


        /*使用编程规范方法时，你可以通过将 FunctionToolCallback 实例传递给 defaultToolCallbacks()
        方法将默认工具添加到 ChatClient.Builder。如果同时提供默认工具和运行时工具，运行时工具将完全覆盖默认工具。*/
        ChatClient chatClient2 = ChatClient.builder(chatModel)
                .defaultToolCallbacks(toolCallback)
                .build();



    }


    public void callTools3() {
        ToolCallback summaryTool = FunctionToolCallback
                .builder("summarize_conversation", new ConversationSummaryTool())
                .description("Summarize the conversation so far")
                .inputType(String.class)
                .build();

        ChatClient.create(chatModel)
                .prompt("What's the weather like in Copenhagen?")
                .toolCallbacks(summaryTool)
                .call()
                .content();

        //toolContext 参数对模型是隐藏的。对于上面的示例，模型只看到 input 在工具模式中 - toolContext 不包含在请求中。

    }


    //在 ReactAgent 中使用工具
    public void callTools4() {

// 创建工具
        ToolCallback weatherTool = FunctionToolCallback
                .builder("get_weather", new WeatherTool())
                .description("Get weather for a given city")
                //.inputType(WeatherInput.class)
                .build();

        ToolCallback searchTool = FunctionToolCallback
                //.builder("search", new SearchFunction())
                .builder("search", () -> "")
                .description("Search for information")
                .inputType(String.class)
                .build();

        // 使用 tools() 方法直接提供工具
        ReactAgent agent = ReactAgent.builder()
                .name("my_agent")
                .model(chatModel)
                .tools(weatherTool, searchTool)  // 直接传入 ToolCallback 实例
                .systemPrompt("You are a helpful assistant with access to weather and search tools.")
                .saver(new MemorySaver())
                .build();



    }

    /*工具逻辑组织在类中
    需要将相关工具分组
    工具方法需要访问类成员变量*/
    public void callTools5() {
// 使用 methodTools() 方法
        CalculatorTools calculatorTools = new CalculatorTools();

        ReactAgent agent = ReactAgent.builder()
                .name("calculator_agent")
                .model(chatModel)
                .description("An agent that can perform calculations")
                .instruction("You are a helpful calculator assistant.")
                .methodTools(calculatorTools)  // 传入带有 @Tool 注解方法的对象
                .saver(new MemorySaver())
                .build();

        // 可以传入多个 methodTools 对象
        WeatherTool weatherTools = new WeatherTool();
        ReactAgent multiAgent = ReactAgent.builder()
                .name("multi_tool_agent")
                .model(chatModel)
                .methodTools(calculatorTools, weatherTools)  // 多个工具对象
                .build();

    }


    //动态工具
    public void dynamicTools() {
        // 创建工具
        ToolCallback searchTool = FunctionToolCallback.builder("search", () -> "")
                .description("Search for information")
                .inputType(String.class)
                .build();

        // 创建 ToolCallbackProvider
        ToolCallbackProvider toolProvider = new CustomToolCallbackProvider(List.of(searchTool));

        // 使用 toolCallbackProviders() 方法
        ReactAgent agent = ReactAgent.builder()
                .name("search_agent")
                .model(chatModel)
                .description("An agent that can search for information")
                .instruction("You are a helpful assistant with search capabilities.")
                .toolCallbackProviders(toolProvider)  // 使用 ToolCallbackProvider
                .saver(new MemorySaver())
                .build();


    }



    //工具名称解析（toolNames + resolver）
    //使用 toolNames() 方法指定工具名称，配合 resolver() 方法提供的 ToolCallbackResolver 来解析工具。这种方式适合工具定义和工具使用分离的场景。
    public void dynamicTools2() {
        // 创建工具（使用复合类型）
        ToolCallback searchTool = FunctionToolCallback.builder("search", () -> "")
                .description("Search for information")
                .inputType(SearchRequest.class)
                .build();

        ToolCallback calculatorTool = FunctionToolCallback.builder("calculator", () -> "")
                .description("Perform arithmetic calculations")
               // .inputType(CalculatorRequest.class)
                .build();

        // 创建 StaticToolCallbackResolver，包含所有工具
        StaticToolCallbackResolver resolver = new StaticToolCallbackResolver(
                List.of(calculatorTool, searchTool));

        // 使用 toolNames() 指定要使用的工具名称，必须配合 resolver() 使用
        ReactAgent agent = ReactAgent.builder()
                .name("multi_tool_agent")
                .model(chatModel)
                .description("An agent with multiple tools")
                .instruction("You are a helpful assistant with access to calculator and search tools.")
                .toolNames("calculator", "search")  // 使用工具名称而不是 ToolCallback 实例
                .resolver(resolver)  // 必须提供 resolver 来解析工具名称
                .saver(new MemorySaver())
                .build();



    }






/*
    @Tool 注解允许您提供有关 tool 的关键信息：
    name：tool 的名称。如果未提供，将使用方法名称。AI model 使用此名称在调用时识别 tool。因此，不允许在同一类中有两个同名 tools。名称必须在特定聊天请求中提供给 model 的所有 tools 中唯一。
    description：tool 的描述，model 可以使用它来理解何时以及如何调用 tool。如果未提供，方法名称将用作 tool 描述。但是，强烈建议提供详细描述，因为这对于 model 理解 tool 的用途以及如何使用它至关重要。未能提供良好的描述可能导致 model 在应该使用时不使用 tool 或错误使用它。
    returnDirect：tool 结果是否应直接返回给客户端或传递回 model。有关更多详细信息，请参阅 返回直接。
    resultConverter：用于将 tool call 的结果转换为 String object 以发送回 AI model 的 ToolCallResultConverter 实现。有关更多详细信息，请参阅 结果转换。
*/

    class DateTimeTools {
        @Tool(description = "Get the current date and time in the user's timezone")
        String getCurrentDateTime() {
            return LocalDateTime.now().atZone(LocaleContextHolder.getTimeZone().toZoneId()).toString();
        }
/*
        @Tool(description = "Set a user alarm for the given time, provided in ISO-8601 format")
        void setAlarm(String time) {
            LocalDateTime alarmTime = LocalDateTime.parse(time, DateTimeFormatter.ISO_DATE_TIME);
            System.out.println("Alarm set for " + alarmTime);
        }*/


        /*
         https://java2ai.com/docs/frameworks/agent-framework/tutorials/tools#%E6%96%B9%E6%B3%95%E4%BD%9C%E4%B8%BA-tools
        @ToolParam 注解允许您提供有关 tool 参数的关键信息：
        description：参数的描述，model 可以使用它来更好地理解如何使用它。例如，参数应该是什么格式，允许什么值等。
        required：参数是必需还是可选的。默认情况下，所有参数都被视为必需。
        如果参数用 @Nullable 注解，除非使用 @ToolParam 注解明确标记为必需，否则将被视为可选。
        */
        @Tool(description = "Set a user alarm for the given time")
        void setAlarm(@ToolParam(description = "Time in ISO-8601 format") String time) {
            LocalDateTime alarmTime = LocalDateTime.parse(time, DateTimeFormatter.ISO_DATE_TIME);
            System.out.println("Alarm set for " + alarmTime);
        }


        //通过编程方式构建 MethodToolCallback 来将方法转换为 tool。
        Method method = ReflectionUtils.findMethod(DateTimeTools.class, "getCurrentDateTime");
        ToolCallback toolCallback = MethodToolCallback.builder()
                .toolDefinition(ToolDefinitions.builder(method)
                        .description("Get the current date and time in the user's timezone")
                        .build())
                .toolMethod(method)
                .toolObject(new DateTimeTools())
                .build();



    }


    // 访问当前对话状态
     class ConversationSummaryTool implements BiFunction<String, ToolContext, String> {

        @Override
        public String apply(String input, ToolContext toolContext) {
            //toolContext 参数对模型是隐藏的。对于上面的示例，模型只看到 input 在工具模式中 - toolContext 不包含在请求中。

            OverAllState state = (OverAllState) toolContext.getContext().get("state");
            RunnableConfig config = (RunnableConfig) toolContext.getContext().get("config");
            // update to extraState will be returned to the Agent loop.
            Map<String, Object> extraState = (Map<String, Object>) toolContext.getContext().get("extraState");

            // 从state中获取消息
            List<Message> messages =  state.value("messages", new ArrayList<>());

            if (messages == null) {
                return "No conversation history available";
            }

            long userMsgs = messages.stream()
                    .filter(m -> m.getMessageType().getValue().equals("user"))
                    .count();
            long aiMsgs = messages.stream()
                    .filter(m -> m.getMessageType().getValue().equals("assistant"))
                    .count();
            long toolMsgs = messages.stream()
                    .filter(m -> m.getMessageType().getValue().equals("tool"))
                    .count();

            return String.format(
                    "Conversation has %d user messages, %d AI responses, and %d tool results",
                    userMsgs, aiMsgs, toolMsgs
            );
        }
    }

    // 定义工具类，使用 @Tool 注解
    public class CalculatorTools {
        @Tool(description = "Add two numbers together")
        public String add(
                @ToolParam(description = "First number") int a,
                @ToolParam(description = "Second number") int b) {
            return String.valueOf(a + b);
        }

        @Tool(description = "Multiply two numbers together")
        public String multiply(
                @ToolParam(description = "First number") int a,
                @ToolParam(description = "Second number") int b) {
            return String.valueOf(a * b);
        }
    }

    // 实现 ToolCallbackProvider 接口
    public class CustomToolCallbackProvider implements ToolCallbackProvider {
        private final List<ToolCallback> toolCallbacks;

        public CustomToolCallbackProvider(List<ToolCallback> toolCallbacks) {
            this.toolCallbacks = toolCallbacks;
        }

        @Override
        public ToolCallback[] getToolCallbacks() {
            return toolCallbacks.toArray(new ToolCallback[0]);
        }
    }



}
