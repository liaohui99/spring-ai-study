package com.example.springaialibaba.example.graph;

import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.action.NodeAction;
import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * @author Gabriel
 * @version 1.0
 * @date 2026/2/27 15:20
 * @description: TODO
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class EvaluateJokesNode implements NodeAction {

    private final ReactAgent evaluateJokeAgent;

    @Override
    public Map<String, Object> apply(OverAllState state) throws Exception {
        String joke = state.value("joke", "");
        Integer frequency = state.value("frequency", 1);
        if (frequency > 3){
            return Map.of("evaluate", "true");
        }
        // ReactAgent.call()总是返回AssistantMessage，我们需要从中提取所需类型
        String responseText = evaluateJokeAgent.call(joke).getText();
        try {
            // 手动解析为Byte类型
            Byte score = Byte.parseByte(responseText.trim());
            if (score < 50 ) {
                return Map.of("evaluate", "fail"); // 返回评分结果
            }
            return Map.of("evaluate", "true"); // 返回评分结果
        }catch (NumberFormatException exception){
            JSONObject jsonObject = JSON.parseObject(responseText);
            Byte score = jsonObject.getByte("score");
            String rating = jsonObject.getString("rating");
            log.info("rating : {}", rating);
            if (score < 50 ) {
                return Map.of("evaluate", "fail", "rating", rating, "score", score); // 返回评分结果
            }
            return Map.of("evaluate", "true", "rating", rating, "score", score); // 返回评分结果
        }
    }


}
