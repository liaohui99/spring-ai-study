package com.example.springaialibaba.example;

import com.alibaba.cloud.ai.agent.python.tool.PythonTool;
import com.alibaba.cloud.ai.dashscope.api.DashScopeApi;
import com.alibaba.cloud.ai.dashscope.chat.DashScopeChatModel;
import com.alibaba.cloud.ai.graph.CompileConfig;
import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.StateGraph;
import com.alibaba.cloud.ai.graph.advisors.SkillPromptAugmentAdvisor;
import com.alibaba.cloud.ai.graph.agent.Agent;
import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.alibaba.cloud.ai.graph.agent.flow.agent.*;
import com.alibaba.cloud.ai.graph.agent.flow.builder.FlowGraphBuilder;
import com.alibaba.cloud.ai.graph.agent.hook.shelltool.ShellToolAgentHook;
import com.alibaba.cloud.ai.graph.agent.hook.skills.SkillsAgentHook;
import com.alibaba.cloud.ai.graph.agent.tools.ShellTool2;
import com.alibaba.cloud.ai.graph.checkpoint.savers.MemorySaver;
import com.alibaba.cloud.ai.graph.exception.GraphRunnerException;
import com.alibaba.cloud.ai.graph.exception.GraphStateException;
import com.alibaba.cloud.ai.graph.skills.registry.SkillRegistry;
import com.alibaba.cloud.ai.graph.skills.registry.classpath.ClasspathSkillRegistry;
import com.alibaba.cloud.ai.graph.skills.registry.filesystem.FileSystemSkillRegistry;
import com.example.springaialibaba.tools.SearchTool;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.SystemPromptTemplate;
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
public class MultiAgentExample {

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
        parallelAgentExample();
    }


    /*
        按顺序执行：Agent按照 subAgents 列表中定义的顺序执行
        状态传递：每个Agent的输出通过 outputKey 存储在状态中，可被后续Agent访问
        消息历史：默认情况下，所有Agent共享消息历史
        推理内容控制：使用 returnReasoningContents 控制是否在消息历史中包含中间推理
     */
    public static void example() throws GraphRunnerException {

        // 创建专业化的子Agent
        ReactAgent writerAgent = ReactAgent.builder()
                .name("writer_agent")
                .model(chatModel)
                .description("专业写作Agent")
                .instruction("你是一个知名的作家，擅长写作和创作。请根据用户的提问进行回答：{input}。")
                .outputKey("article")
                .build();

        ReactAgent reviewerAgent = ReactAgent.builder()
                .name("reviewer_agent")
                .model(chatModel)
                .description("专业评审Agent")
                .instruction("你是一个知名的评论家，擅长对文章进行评论和修改。" +
                        "对于散文类文章，请确保文章中必须包含对于西湖风景的描述。待评论文章： {article} 最终只返回修改后的文章，不要包含任何评论信息。")
                .outputKey("reviewed_article")
                .build();

        // 创建顺序Agent
        SequentialAgent blogAgent = SequentialAgent.builder()
                .name("blog_agent")
                .description("根据用户给定的主题写一篇文章，然后将文章交给评论员进行评论")
                .subAgents(List.of(writerAgent, reviewerAgent))
                .build();

        // 使用
        Optional<OverAllState> result = blogAgent.invoke("帮我写一个100字左右的散文");

        if (result.isPresent()) {
            OverAllState state = result.get();
            // 访问第一个Agent的输出
            state.value("article").ifPresent(article -> {
                if (article instanceof AssistantMessage) {
                    System.out.println("原始文章: " + ((AssistantMessage) article).getText());
                }
            });
            // 访问第二个Agent的输出
            state.value("reviewed_article").ifPresent(reviewedArticle -> {
                if (reviewedArticle instanceof AssistantMessage) {
                    System.out.println("评审后文章: " + ((AssistantMessage) reviewedArticle).getText());
                }
            });
        }

        if (result.isPresent()) {
            // 消息历史将包含所有工具调用和推理过程
            List<Message> messages = (List<Message>) result.get().value("messages").orElse(List.of());
            System.out.println("消息数量: " + messages.size()); // 包含所有中间步骤
        }


    }


    //并行执行（Parallel Agent）ParallelAgent 实现示例
    public static void parallelAgentExample() throws GraphRunnerException {
        // 创建多个专业化Agent
        ReactAgent proseWriterAgent = ReactAgent.builder()
                .name("prose_writer_agent")
                .model(chatModel)
                .description("专门写散文的AI助手")
                .instruction("你是一个知名的散文作家，擅长写优美的散文。" +
                        "用户会给你一个主题：{input}，你只需要创作一篇100字左右的散文。")
                .outputKey("prose_result")
                .build();

        ReactAgent poemWriterAgent = ReactAgent.builder()
                .name("poem_writer_agent")
                .model(chatModel)
                .description("专门写现代诗的AI助手")
                .instruction("你是一个知名的现代诗人，擅长写现代诗。" +
                        "用户会给你的主题是：{input}，你只需要创作一首现代诗。")
                .outputKey("poem_result")
                .build();

        ReactAgent summaryAgent = ReactAgent.builder()
                .name("summary_agent")
                .model(chatModel)
                .description("专门做内容总结的AI助手")
                .instruction("你是一个专业的内容分析师，擅长对主题进行总结和提炼。" +
                        "用户会给你一个主题：{input}，你只需要对这个主题进行简要总结。")
                .outputKey("summary_result")
                .build();

        // 创建并行Agent
        ParallelAgent parallelAgent = ParallelAgent.builder()
                .name("parallel_creative_agent")
                .description("并行执行多个创作任务，包括写散文、写诗和做总结")
                .mergeOutputKey("merged_results")
                .subAgents(List.of(proseWriterAgent, poemWriterAgent, summaryAgent))
                .mergeStrategy(new ParallelAgent.DefaultMergeStrategy())
                .build();

        // 使用
        Optional<OverAllState> result = parallelAgent.invoke("以'西湖'为主题");

        if (result.isPresent()) {
            OverAllState state = result.get();

            // 访问各个Agent的输出
            state.value("prose_result").ifPresent(r ->
                    System.out.println("散文: " + r));
            state.value("poem_result").ifPresent(r ->
                    System.out.println("诗歌: " + r));
            state.value("summary_result").ifPresent(r ->
                    System.out.println("总结: " + r));

            // 访问合并后的结果
            state.value("merged_results").ifPresent(r ->
                    System.out.println("合并结果: " + r));
        }

        // 使用自定义合并策略
        ParallelAgent parallelAgent2 = ParallelAgent.builder()
                .name("parallel_agent")
                .subAgents(List.of(proseWriterAgent, poemWriterAgent, summaryAgent))
                .mergeStrategy(new CustomMergeStrategy())
                .mergeOutputKey("final_merged_result")
                .build();
    }

    //路由（LlmRoutingAgent）
    public static void routingAgentExample() throws GraphRunnerException {


        // 创建专业化的子Agent
        ReactAgent writerAgent = ReactAgent.builder()
                .name("writer_agent")
                .model(chatModel)
                .description("擅长创作各类文章，包括散文、诗歌等文学作品")
                .instruction("你是一个知名的作家，擅长写作和创作。请根据用户的提问进行回答。")
                .outputKey("writer_output")
                .build();

        ReactAgent reviewerAgent = ReactAgent.builder()
                .name("reviewer_agent")
                .model(chatModel)
                .description("擅长对文章进行评论、修改和润色")
                .instruction("你是一个知名的评论家，擅长对文章进行评论和修改。" +
                        "对于散文类文章，请确保文章中必须包含对于西湖风景的描述。")
                .outputKey("reviewer_output")
                .build();

        ReactAgent translatorAgent = ReactAgent.builder()
                .name("translator_agent")
                .model(chatModel)
                .description("擅长将文章翻译成各种语言")
                .instruction("你是一个专业的翻译家，能够准确地将文章翻译成目标语言。")
                .outputKey("translator_output")
                .build();

        // 创建路由Agent
        LlmRoutingAgent routingAgent = LlmRoutingAgent.builder()
                .name("content_routing_agent")
                .description("根据用户需求智能路由到合适的专家Agent")
                .model(chatModel)
                .subAgents(List.of(writerAgent, reviewerAgent, translatorAgent))
                .build();

        // 使用 - LLM会自动选择最合适的Agent
        Optional<OverAllState> result1 = routingAgent.invoke("帮我写一篇关于春天的散文");
        // LLM会路由到 writerAgent
        Optional<OverAllState> result2 = routingAgent.invoke("请帮我修改这篇文章：春天来了，花开了。");
        // LLM会路由到 reviewerAgent
        Optional<OverAllState> result3 = routingAgent.invoke("请将以下内容翻译成英文：春暖花开");
        // LLM会路由到 translatorAgent
    }

    //监督者（SupervisorAgent）
    public static void supervisorAgentExample() throws GraphRunnerException {

        // 创建专业化的子Agent
        ReactAgent writerAgent = ReactAgent.builder()
                .name("writer_agent")
                .model(chatModel)
                .description("擅长创作各类文章，包括散文、诗歌等文学作品")
                .instruction("你是一个知名的作家，擅长写作和创作。请根据用户的提问进行回答。")
                .outputKey("writer_output")
                .build();

        ReactAgent translatorAgent = ReactAgent.builder()
                .name("translator_agent")
                .model(chatModel)
                .description("擅长将文章翻译成各种语言")
                .instruction("你是一个专业的翻译家，能够准确地将文章翻译成目标语言。")
                .outputKey("translator_output")
                .build();

        // 创建监督者Agent
        SupervisorAgent supervisorAgent = SupervisorAgent.builder()
                .name("content_supervisor")
                .description("内容管理监督者，负责协调写作、翻译等任务")
                .model(chatModel)
                .subAgents(List.of(writerAgent, translatorAgent))
                .build();

        // 使用 - 监督者会根据任务自动路由并支持多步骤处理
        Optional<OverAllState> result = supervisorAgent.invoke("帮我写一篇关于春天的短文");


    }


    //自定义合并策略
/*    public void customMergeStrategy() {
// 创建条件路由Agent
        ConditionalAgent conditionalAgent = ConditionalAgent.builder()
                .name("priority_router")
                .description("根据紧急程度路由请求")
                .condition(isUrgent)
                .trueAgent(urgentAgent)
                .falseAgent(normalAgent)
                .build();

// 使用
        Optional<OverAllState> result1 = conditionalAgent.invoke("这是一个紧急问题需要立即处理");
// 会路由到 urgentAgent

        Optional<OverAllState> result2 = conditionalAgent.invoke("请帮我分析一下这个问题");
// 会路由到 normalAgent

    }*/

    //使用自定义Agent
    public static void customAgentExample() throws GraphRunnerException {
        // 创建两个分支Agent
        ReactAgent urgentAgent = ReactAgent.builder()
                .name("urgent_handler")
                .model(chatModel)
                .description("处理紧急请求")
                .instruction("你需要快速响应紧急情况...")
                .outputKey("urgent_result")
                .build();

        ReactAgent normalAgent = ReactAgent.builder()
                .name("normal_handler")
                .model(chatModel)
                .description("处理常规请求")
                .instruction("你可以详细分析和处理常规请求...")
                .outputKey("normal_result")
                .build();

        // 定义条件：检查输入是否包含"紧急"关键字
        Predicate<Map<String, Object>> isUrgent = state -> {
            Object input = state.get("input");
            if (input instanceof String) {
                return ((String) input).contains("紧急") || ((String) input).contains("urgent");
            }
            return false;
        };

        // 创建条件路由Agent
        ConditionalAgent conditionalAgent = ConditionalAgent.builder()
                .name("priority_router")
                .description("根据紧急程度路由请求")
                .condition(isUrgent)
                .trueAgent(urgentAgent)
                .falseAgent(normalAgent)
                .build();

        // 使用
        Optional<OverAllState> result1 = conditionalAgent.invoke("这是一个紧急问题需要立即处理");
        // 会路由到 urgentAgent

        Optional<OverAllState> result2 = conditionalAgent.invoke("请帮我分析一下这个问题");
        // 会路由到 normalAgent


    }

    //混合模式示例
    public static void mixedModeExample() throws GraphRunnerException {
        // 1. 创建研究Agent（并行执行）
        ReactAgent webResearchAgent = ReactAgent.builder()
                .name("web_research")
                .model(chatModel)
                .description("从互联网搜索信息")
                .instruction("请搜索并收集关于以下主题的信息：{input}")
                .outputKey("web_data")
                .build();

        ReactAgent dbResearchAgent = ReactAgent.builder()
                .name("db_research")
                .model(chatModel)
                .description("从数据库查询信息")
                .instruction("请从数据库中查询并收集关于以下主题的信息：{input}")
                .outputKey("db_data")
                .build();

        ParallelAgent researchAgent = ParallelAgent.builder()
                .name("parallel_research")
                .description("并行收集多个数据源的信息")
                .subAgents(List.of(webResearchAgent, dbResearchAgent))
                .mergeOutputKey("research_data")
                .build();

        // 2. 创建分析Agent
        ReactAgent analysisAgent = ReactAgent.builder()
                .name("analysis_agent")
                .model(chatModel)
                .description("分析研究数据")
                .instruction("请分析以下收集到的数据并提供见解：{research_data}")
                .outputKey("analysis_result")
                .build();

        // 3. 创建报告Agent（路由选择格式）
        ReactAgent pdfReportAgent = ReactAgent.builder()
                .name("pdf_report")
                .model(chatModel)
                .description("生成PDF格式报告")
                .instruction("""
                            请根据研究结果和分析结果生成一份PDF格式的报告。
                            
                            研究结果：{research_data}
                            分析结果：{analysis_result}
                            """)
                .outputKey("pdf_report")
                .build();

        ReactAgent htmlReportAgent = ReactAgent.builder()
                .name("html_report")
                .model(chatModel)
                .description("生成HTML格式报告")
                .instruction("""
                            请根据研究结果和分析结果生成一份HTML格式的报告。
                            
                            研究结果：{research_data}
                            分析结果：{analysis_result}
                            """)
                .outputKey("html_report")
                .build();

        LlmRoutingAgent reportAgent = LlmRoutingAgent.builder()
                .name("report_router")
                .description("根据需求选择报告格式")
                .model(chatModel)
                .subAgents(List.of(pdfReportAgent, htmlReportAgent))
                .build();

        // 4. 组合成顺序工作流
        SequentialAgent hybridWorkflow = SequentialAgent.builder()
                .name("research_workflow")
                .description("完整的研究工作流：并行收集 -> 分析 -> 路由生成报告")
                .subAgents(List.of(researchAgent, analysisAgent, reportAgent))
                .build();

        // 使用
        Optional<OverAllState> result = hybridWorkflow.invoke("研究AI技术趋势并生成HTML报告");


    }


    /**
     * 循环Agent：重复执行直到满足退出条件
     */
    class CustomLoopAgent extends FlowAgent {

        private final Predicate<Map<String, Object>> exitCondition;
        private final int maxIterations;

        protected CustomLoopAgent(
                String name, String description, CompileConfig compileConfig, List<Agent> subAgents,
                Predicate<Map<String, Object>> exitCondition, int maxIterations) {
            super(name, description, compileConfig, subAgents);
            this.exitCondition = exitCondition;
            this.maxIterations = maxIterations;
        }

        @Override
        protected StateGraph buildSpecificGraph(FlowGraphBuilder.FlowGraphConfig config)
                throws GraphStateException {
            // 构建带有循环逻辑的图
            return FlowGraphBuilder.buildGraph(
                    "loop_graph",
                    FlowGraphBuilder.FlowGraphConfig.builder()
                            .name("loop_graph")
                            .mainAgent(this)
                            .rootAgent(this)
                            .subAgents(subAgents)
                            .conditionalAgents(new HashMap<>())
            );
        }

        // Builder implementation...
    }


    static class CustomMergeStrategy implements ParallelAgent.MergeStrategy {
        @Override
        public Map<String, Object> merge(Map<String, Object> mergedState, OverAllState state) {
            // 从每个Agent的状态中提取输出
            state.data().forEach((key, value) -> {
                if (key.endsWith("_result")) {
                    Message message = (Message) value;
                    Object existing = mergedState.get("all_results");
                    if (existing == null) {
                        mergedState.put("all_results", message.getText());
                    } else {
                        mergedState.put("all_results", existing + message.getText());
                    }
                }
            });
            return mergedState;
        }
    }


}
