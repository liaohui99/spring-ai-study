package com.example.springaialibaba.example;

/**
 * @author Gabriel
 * @version 1.0
 * @date 2026/2/24 13:36
 * @description: TODO
 */

import com.alibaba.cloud.ai.graph.*;
import com.alibaba.cloud.ai.graph.action.NodeAction;
import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.alibaba.cloud.ai.graph.agent.flow.node.TransparentNode;
import com.alibaba.cloud.ai.graph.state.strategy.ReplaceStrategy;
import com.alibaba.cloud.ai.graph.streaming.StreamingOutput;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.tool.ToolCallback;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.alibaba.cloud.ai.graph.action.AsyncNodeAction.node_async;


public class AgentWorkflowExample {

    public void buildWorkflowWithAgent(ChatModel chatModel) throws Exception {
        // 创建专门的数据分析 Agent
        ReactAgent analysisAgent = ReactAgent.builder()
                .name("data_analyzer")
                .model(chatModel)
                .instruction("你是一个数据分析专家，负责分析数据并提供洞察，请分析以下输入数据：{input}")
                .outputKey("analysis_result")
                .build();

        // 创建报告生成 Agent
        ReactAgent reportAgent = ReactAgent.builder()
                .name("report_generator")
                .model(chatModel)
                .instruction("你是一个报告生成专家，负责将分析结果 {analysis_result} 转化为专业报告")
                .outputKey("final_report")
                .build();

        // 定义状态管理策略
        KeyStrategyFactory keyStrategyFactory = () -> {
            HashMap<String, KeyStrategy> strategies = new HashMap<>();
            strategies.put("input", new ReplaceStrategy());
            return strategies;
        };

        // 构建包含 Agent 的工作流
        StateGraph workflow = new StateGraph(keyStrategyFactory);

        // 将 Agent 作为 SubGraph Node 添加
        workflow.addNode(analysisAgent.name(), analysisAgent.asNode(
                true, // includeContents: 是否传递父图的消息历史
                false // returnReasoningContents: 是否返回推理过程
        ));

        workflow.addNode(reportAgent.name(), reportAgent.asNode(
                true,
                false
        ));

        // 定义流程
        workflow.addEdge(StateGraph.START, analysisAgent.name());
        workflow.addEdge(analysisAgent.name(), reportAgent.name());
        workflow.addEdge(reportAgent.name(), StateGraph.END);

        // 编译并执行工作流
        CompiledGraph compiledGraph = workflow.compile(CompileConfig.builder().build());
        NodeOutput lastOutput = compiledGraph.stream(Map.of("input", "2025年全年销量100亿，毛利率 23%，净利率 13%。2024年全年销量80亿，毛利率 20%，净利率 8%。"))
                .doOnNext(output -> {
                    if (output instanceof StreamingOutput<?> streamingOutput) {
                        System.out.println("Output from node " + streamingOutput.node() + ": " + streamingOutput.message().getText());
                    }
                })
                .blockLast();

        System.out.println("最终结果，包含所有节点状态：" + lastOutput.state().data());
    }


    public void multiAgentWorkflow(
            ChatModel chatModel,
            ToolCallback searchTool,
            ToolCallback analysisTool,
            ToolCallback summaryTool) throws Exception {

        // 1. 创建信息收集 Agent
        ReactAgent researchAgent = ReactAgent.builder()
                .name("researcher")
                .model(chatModel)
                .instruction("你是一个研究专家，负责收集和整理相关信息，请研究主题： {input}")
                .tools(searchTool)
                .outputKey("research_data")
                .enableLogging(true)
                .build();

        // 2. 创建数据分析 Agent
        ReactAgent analysisAgent = ReactAgent.builder()
                .name("analyst")
                .model(chatModel)
                .instruction("你是一个分析专家，负责深入分析关于主题 {input} 的研究数据。数据如下： {research_data}")
                .tools(analysisTool)
                .outputKey("analysis_result")
                .enableLogging(true)
                .build();

        // 3. 创建总结 Agent
        ReactAgent summaryAgent = ReactAgent.builder()
                .name("summarizer")
                .model(chatModel)
                .instruction("你是一个总结专家，负责将分析结果提炼为简洁的结论，结果：{analysis_result}")
                .tools(summaryTool)
                .outputKey("final_summary")
                .enableLogging(true)
                .build();

        // 定义状态管理策略
        KeyStrategyFactory keyStrategyFactory = () -> {
            HashMap<String, KeyStrategy> strategies = new HashMap<>();
            strategies.put("input", new ReplaceStrategy());
            return strategies;
        };

        // 4. 构建工作流
        StateGraph workflow = new StateGraph(keyStrategyFactory);

        // 添加 Agent 节点
        workflow.addNode(researchAgent.name(), researchAgent.asNode(
                true,    // 包含历史消息
                false    // 不返回推理过程
        ));

        workflow.addNode(analysisAgent.name(), analysisAgent.asNode(
                true,
                false
        ));

        workflow.addNode(summaryAgent.name(), summaryAgent.asNode(
                true,
                true     // 返回完整推理过程
        ));

        // 定义顺序执行流程
        workflow.addEdge(StateGraph.START, researchAgent.name());
        workflow.addEdge(researchAgent.name(), analysisAgent.name());
        workflow.addEdge(analysisAgent.name(), summaryAgent.name());
        workflow.addEdge(summaryAgent.name(), StateGraph.END);

        // 编译并执行工作流
        CompiledGraph compiledGraph = workflow.compile(CompileConfig.builder().build());
        NodeOutput finalOutput = compiledGraph.stream(Map.of("input", "帮我做一份关于AI Agent的研究报告"))
                .doOnNext(output -> {
                    if (output instanceof StreamingOutput<?> streamingOutput) {
                        System.out.println("Output from node " + streamingOutput.node() + ": " + streamingOutput.message().getText());
                    }
                })
                .blockLast();

        System.out.println("多Agent研究工作流构建完成");
        System.out.println("最终输出: " + finalOutput.state().value("final_summary").orElse("无"));
    }


    //并行执行
    public void parallelWorkflow(
            ChatModel chatModel,
            ToolCallback searchTool,
            ToolCallback analysisTool,
            ToolCallback summaryTool) throws Exception {
        // 并行执行示例
        StateGraph workflow = new StateGraph();
        workflow.addNode("parallel_start", node_async(new TransparentNode()));

        // 添加多个并行 Agent（注意：outputKey 在 builder 中设置）
        ReactAgent agent1 = ReactAgent.builder()
                .name("agent1")
                .model(chatModel)
                .instruction("Agent 1 的指令")
                .outputKey("result1")
                .build();

        ReactAgent agent2 = ReactAgent.builder()
                .name("agent2")
                .model(chatModel)
                .instruction("Agent 2 的指令")
                .outputKey("result2")
                .build();

        ReactAgent agent3 = ReactAgent.builder()
                .name("agent3")
                .model(chatModel)
                .instruction("Agent 3 的指令")
                .outputKey("result3")
                .build();

        workflow.addNode("agent1", agent1.asNode(true, false));
        workflow.addNode("agent2", agent2.asNode(true, false));
        workflow.addNode("agent3", agent3.asNode(true, false));

        // 聚合结果
        workflow.addNode("aggregator", node_async(new ParallelResultAggregatorNode("merged_result")));

        // 设置并行执行
        workflow.addEdge(StateGraph.START, "parallel_start");
        workflow.addEdge("parallel_start", List.of("agent1", "agent2", "agent3"));
        workflow.addEdge(List.of("agent1", "agent2", "agent3"), "aggregator");
        workflow.addEdge("aggregator", StateGraph.END);
    }


    class ParallelResultAggregatorNode implements NodeAction {

        private final String outputKey;

        public ParallelResultAggregatorNode(String outputKey) {
            this.outputKey = outputKey;
        }

        @Override
        public Map<String, Object> apply(OverAllState state) throws Exception {
            // 收集所有并行任务的结果
            List<String> results = new ArrayList<>();

            // 假设并行任务将结果存储在不同的键中
            state.value("result_1").ifPresent(r -> results.add(r.toString()));
            state.value("result_2").ifPresent(r -> results.add(r.toString()));
            state.value("result_3").ifPresent(r -> results.add(r.toString()));

            // 聚合结果
            String aggregatedResult = String.join(" ---", results);

            Map<String, Object> output = new HashMap<>();
            output.put(outputKey, aggregatedResult);
            return output;
        }
    }
}
