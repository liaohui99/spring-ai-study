package com.example.springaialibaba.example;

import com.alibaba.cloud.ai.dashscope.api.DashScopeApi;
import com.alibaba.cloud.ai.dashscope.chat.DashScopeChatModel;
import com.alibaba.cloud.ai.graph.CompileConfig;
import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.StateGraph;
import com.alibaba.cloud.ai.graph.agent.Agent;
import com.alibaba.cloud.ai.graph.agent.AgentTool;
import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.alibaba.cloud.ai.graph.agent.flow.agent.*;
import com.alibaba.cloud.ai.graph.agent.flow.builder.FlowGraphBuilder;
import com.alibaba.cloud.ai.graph.exception.GraphRunnerException;
import com.alibaba.cloud.ai.graph.exception.GraphStateException;
import com.example.springaialibaba.tools.SearchTool;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.tool.function.FunctionToolCallback;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * @author Gabriel
 * @version 1.0
 * @date 2026/2/10 11:24
 * @description: TODO
 */
public class ToolsAgentExample {

    // 创建 DashScope API 实例
    static DashScopeApi dashScopeApi = DashScopeApi.builder()
            .apiKey(System.getenv("BAI_LIAN_API_KEY"))
            .build();

    // 创建 ChatModel
    static ChatModel chatModel = DashScopeChatModel.builder()
            .dashScopeApi(dashScopeApi)
            .build();

    static FunctionToolCallback<String, String> toolCallback = FunctionToolCallback.builder("get_time", new SearchTool())
            .description("Obtain the current time")
            .inputType(String.class)
            .build();

    static ReactAgent agent = ReactAgent.builder()
            .name("my_agent")
            .model(chatModel)
            .systemPrompt("你是一个专业的技术助手。请准确、简洁地回答问题。")
            .tools(toolCallback)
            .build();

    public static void main(String[] args) throws GraphRunnerException {
        //example();
    }

    public static void example() throws GraphRunnerException {

        // 创建子Agent
        ReactAgent writerAgent = ReactAgent.builder()
                .name("writer_agent")
                .model(chatModel)
                .description("可以写文章")
                .instruction("你是一个知名的作家，擅长写作和创作。请根据用户的提问进行回答。")
                .build();

        // 创建主Agent，将子Agent作为工具
        ReactAgent blogAgent = ReactAgent.builder()
                .name("blog_agent")
                .model(chatModel)
                .instruction("根据用户给定的主题写一篇文章。使用写作工具来完成任务。")
                .tools(AgentTool.getFunctionToolCallback(writerAgent))
                .build();

        // 使用
        Optional<OverAllState> result = blogAgent.invoke("帮我写一个100字左右的散文");
    }


    //控制子Agent的输入
    public static void example2() throws GraphRunnerException {


        // 定义子Agent的输入Schema（标准 JSON Schema 格式）
        String writerInputSchema = """
                {
                      "type": "object",
                      "properties": {
                          "topic": {
                              "type": "string"
                          },
                          "wordCount": {
                              "type": "integer"
                          },
                          "style": {
                              "type": "string"
                          }
                      },
                      "required": ["topic", "wordCount", "style"]
                  }
                """;

        ReactAgent writerAgent = ReactAgent.builder()
                .name("structured_writer_agent")
                .model(chatModel)
                .description("根据结构化输入写文章")
                .instruction("你是一个专业作家。请严格按照输入的主题、字数和风格要求创作文章。")
                .inputSchema(writerInputSchema)
                .build();

        ReactAgent coordinatorAgent = ReactAgent.builder()
                .name("coordinator_agent")
                .model(chatModel)
                .instruction("你需要调用写作工具来完成用户的写作请求。请根据用户需求，使用结构化的参数调用写作工具。")
                .tools(AgentTool.getFunctionToolCallback(writerAgent))
                .build();

        Optional<OverAllState> result = coordinatorAgent.invoke("请写一篇关于春天的散文，大约150字");
    }

    //使用 inputType
    public static void example3() throws GraphRunnerException {

        // 定义输入类型
        record ArticleRequest(
                String topic, // 文章主题
                int wordCount, // 字数要求
                String style // 文章风格
        ) {}

        ReactAgent writerAgent = ReactAgent.builder()
                .name("typed_writer_agent")
                .model(chatModel)
                .description("根据类型化输入写文章")
                .instruction("你是一个专业作家。请严格按照输入的 topic（主题）、wordCount（字数）和 style（风格）要求创作文章。")
                .inputType(ArticleRequest.class)
                .build();

        ReactAgent coordinatorAgent = ReactAgent.builder()
                .name("coordinator_with_type_agent")
                .model(chatModel)
                .instruction("你需要调用写作工具来完成用户的写作请求。工具接收 JSON 格式的参数。")
                .tools(AgentTool.getFunctionToolCallback(writerAgent))
                .build();

        Optional<OverAllState> result = coordinatorAgent.invoke("请写一篇关于秋天的现代诗，大约100字");


    }




    //多个子Agent作为工具
    public static void example4() throws GraphRunnerException {
        // 创建写作Agent
        ReactAgent writerAgent = ReactAgent.builder()
                .name("writer_agent")
                .model(chatModel)
                .description("专门负责创作文章和内容生成")
                .instruction("你是一个专业作家，擅长各类文章创作。")
                .build();

        // 创建翻译Agent
        ReactAgent translatorAgent = ReactAgent.builder()
                .name("translator_agent")
                .model(chatModel)
                .description("专门负责文本翻译工作")
                .instruction("你是一个专业翻译，能够准确翻译多种语言。")
                .build();

        // 创建总结Agent
        ReactAgent summarizerAgent = ReactAgent.builder()
                .name("summarizer_agent")
                .model(chatModel)
                .description("专门负责内容总结和提炼")
                .instruction("你是一个内容总结专家，擅长提炼关键信息。")
                .build();

        // 创建主Agent，集成多个工具
        ReactAgent multiToolAgent = ReactAgent.builder()
                .name("multi_tool_coordinator")
                .model(chatModel)
                .instruction("你可以访问多个专业工具：写作、翻译和总结。根据用户需求选择合适的工具来完成任务。")
                .tools(
                        AgentTool.getFunctionToolCallback(writerAgent),
                        AgentTool.getFunctionToolCallback(translatorAgent),
                        AgentTool.getFunctionToolCallback(summarizerAgent)
                )
                .build();

        // 使用 - 主Agent会根据需求自动选择合适的工具
        Optional<OverAllState> result = multiToolAgent.invoke("请写一篇关于AI的文章，然后翻译成英文，最后给出摘要");

    }


}
