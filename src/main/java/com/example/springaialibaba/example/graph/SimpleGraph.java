package com.example.springaialibaba.example.graph;

import com.alibaba.cloud.ai.graph.*;
import com.alibaba.cloud.ai.graph.action.AsyncEdgeAction;
import com.alibaba.cloud.ai.graph.action.NodeAction;
import com.alibaba.cloud.ai.graph.checkpoint.config.SaverConfig;
import com.alibaba.cloud.ai.graph.checkpoint.savers.MemorySaver;
import com.alibaba.cloud.ai.graph.exception.GraphStateException;
import com.alibaba.cloud.ai.graph.state.strategy.AppendStrategy;
import com.alibaba.cloud.ai.graph.state.strategy.ReplaceStrategy;
import org.springframework.context.annotation.Bean;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

import static com.alibaba.cloud.ai.graph.action.AsyncNodeAction.node_async;

/**
 * @author Gabriel
 * @version 1.0
 * @date 2026/2/27 15:00
 * @description: TODO
 */
@Component
public class SimpleGraph {


    public static KeyStrategyFactory createKeyStrategyFactory() {
        // 定义状态策略
        return () -> {
            Map<String, KeyStrategy> keyStrategyMap = new HashMap<>();
            keyStrategyMap.put("input", new ReplaceStrategy());
            keyStrategyMap.put("joke", new ReplaceStrategy());
            keyStrategyMap.put("messages", new AppendStrategy());
            keyStrategyMap.put("score", new ReplaceStrategy());
            keyStrategyMap.put("evaluate", new ReplaceStrategy());
            return keyStrategyMap;
        };
    }

    @Bean
    public CompiledGraph jokeGraph(NodeAction generateJokesNode, NodeAction evaluateJokesNode) throws GraphStateException {
        // 创建内存检查点器
        MemorySaver checkPointer = new MemorySaver();

        SaverConfig saverConfig = SaverConfig.builder()
                .register(checkPointer)
                .build();

        return new StateGraph(createKeyStrategyFactory())
                .addNode("generateJokes", node_async(generateJokesNode))
                .addNode("evaluateJokes", node_async(evaluateJokesNode))
                .addEdge(StateGraph.START, "generateJokes")
                .addEdge("generateJokes", "evaluateJokes")
                .addConditionalEdges("evaluateJokes",
                        AsyncEdgeAction.edge_async(state -> state.value("evaluate", "true")),
                        Map.of("true", StateGraph.END, "false", "generateJokes"))
                .compile(
                        CompileConfig.builder()
                                .saverConfig(saverConfig)
                                .build()
                );

    }


}
