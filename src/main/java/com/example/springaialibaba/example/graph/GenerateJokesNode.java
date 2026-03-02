package com.example.springaialibaba.example.graph;

import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.action.NodeAction;
import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * @author Gabriel
 * @version 1.0
 * @date 2026/2/27 15:20
 * @description: TODO
 */
@Component
@RequiredArgsConstructor
public class GenerateJokesNode implements NodeAction {

    private final ReactAgent generateJokeAgent;

    @Override
    public Map<String, Object> apply(OverAllState state) throws Exception {
        String input = state.value("input", "随机");
        /*if (input ==  null || input.isEmpty()){
            return null;
        }
        */
        String text = generateJokeAgent.call("根据主题生成,主题为: "+input).getText();
        return Map.of("joke", text);
    }


}
