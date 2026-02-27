package com.example.springaialibaba.controller;

import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.alibaba.cloud.ai.graph.exception.GraphRunnerException;
import com.alibaba.fastjson.JSON;
import com.example.springaialibaba.service.AliBaiLianService;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 阿里云百炼控制器
 * 用于测试阿里云百炼API的调用
 */
@RestController
@RequiredArgsConstructor
public class AliBaiLianController {

    private final AliBaiLianService aliBaiLianService;
    private final ReactAgent reactAgent;
    private final ReactAgent toolsReactAgent;


    /**
     * 测试AI对话接口
     * @param message 用户消息
     * @return AI响应
     */
    @GetMapping("/chat")
    public String chat(@RequestParam String message) {
        return aliBaiLianService.chat(message);
    }


    @GetMapping("/chat/react")
    public String chatReactAgent (@RequestParam String message) throws GraphRunnerException {
        AssistantMessage call = reactAgent.call(message);
        return JSON.toJSONString(call);
    }

    @GetMapping("/chat/react/tools")
    public String chatToolsReactAgent (@RequestParam String message) throws GraphRunnerException {
        AssistantMessage call = toolsReactAgent.call(message);
        return JSON.toJSONString(call);
    }

}