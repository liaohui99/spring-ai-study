package com.example.springaialibaba.demo.conifg.graph;

import com.alibaba.cloud.ai.graph.*;
import com.alibaba.cloud.ai.graph.action.AsyncEdgeAction;
import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.alibaba.cloud.ai.graph.checkpoint.config.SaverConfig;
import com.alibaba.cloud.ai.graph.checkpoint.savers.MemorySaver;
import com.alibaba.cloud.ai.graph.exception.GraphStateException;
import com.alibaba.cloud.ai.graph.state.strategy.AppendStrategy;
import com.alibaba.cloud.ai.graph.state.strategy.ReplaceStrategy;
import org.springframework.context.annotation.Bean;

import java.util.HashMap;
import java.util.Map;

import static com.alibaba.cloud.ai.graph.StateGraph.END;
import static com.alibaba.cloud.ai.graph.StateGraph.START;

/**
 * @author Gabriel
 * @version 1.0
 * @date 2026/2/27 14:54
 * @description: TODO
 */
public class GraphConfig {

    public static KeyStrategyFactory createKeyStrategyFactory() {
        // 定义状态策略
        return () -> {
            Map<String, KeyStrategy> keyStrategyMap = new HashMap<>();
            keyStrategyMap.put("messages", new AppendStrategy());
            keyStrategyMap.put("needStop", new ReplaceStrategy());
            return keyStrategyMap;
        };
    }

    @Bean
    public CompiledGraph buildGraph() throws GraphStateException {
        // 创建内存检查点器
        MemorySaver checkpointer = new MemorySaver();

        SaverConfig saverConfig = SaverConfig.builder()
                .register(checkpointer)
                .build();

        // 构建图
        StateGraph stateGraph = new StateGraph(createKeyStrategyFactory())
                //.addNode("stopAgent", createStopNode(stopAgent))
                //.addNode("QAndAAgent", QAndA(QAndAAgent))
                .addEdge(START, "stopAgent")
                .addConditionalEdges("stopAgent",
                        AsyncEdgeAction.edge_async(state -> state.value("needStop","false")),
                        Map.of("true",StateGraph.END,"false", "QAndAAgent"))
                .addEdge("QAndAAgent", END);

        // 使用检查点器编译图
        return stateGraph.compile(
                CompileConfig.builder()
                        .saverConfig(saverConfig)
                        .build()
        );
    }


}
