package com.example.springaialibaba.demo.adapt;

import com.alibaba.cloud.ai.graph.CompiledGraph;
import com.alibaba.cloud.ai.graph.NodeOutput;
import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.RunnableConfig;
import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.alibaba.cloud.ai.graph.checkpoint.savers.MemorySaver;
import com.alibaba.cloud.ai.graph.exception.GraphRunnerException;
import com.alibaba.cloud.ai.graph.streaming.OutputType;
import com.alibaba.cloud.ai.graph.streaming.StreamingOutput;
import com.alibaba.fastjson.JSON;
import com.example.springaialibaba.service.AliBaiLianService;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 阿里云百炼控制器
 * 用于测试阿里云百炼API的调用
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/graph")
public class GraphController {

    private final CompiledGraph buildGraph;

    @GetMapping("/conditionalGraph")
    public Map<String, Object> conditionalGraph(@RequestParam("topic") String topic) {
        Optional<OverAllState> overAllStateOptional = buildGraph.invoke(Map.of("topic", topic));
        Map<String, Object> data = overAllStateOptional.map(OverAllState::data).orElse(Map.of());
        return data;
    }

    /**
     * 测试AI对话接口 - 支持流式响应
     *
     * @param message 用户消息
     * @return AI响应 - 流式传输
     */
    @GetMapping(value = "/chat", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<String> chat(@RequestParam String message) {
        RunnableConfig config = RunnableConfig.builder()
                .threadId("user-session-1")
                .build();

        Map<String, Object> input = Map.of(
                "messages", List.of(
                        Map.of("role", "user", "content", message)
                )
        );

        Flux<NodeOutput> stream = buildGraph.stream(input, config);
        
        return stream.map(nodeOutput -> {
            String output = nodeOutput.state().value("output").toString();
            
            // Format as Server-Sent Event data
            return "data: " + output + "\n\n";
        })
        .onErrorReturn("data: Error occurred during streaming\n\n");
    }

    /**
     * 流式聊天接口 - 提供更详细的流式数据
     *
     * @param message 用户消息
     * @return AI响应 - 详细流式传输
     */
    @GetMapping(value = "/chat-stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<String> chatStream(@RequestParam String message) {
        RunnableConfig config = RunnableConfig.builder()
                .threadId("user-session-1")
                .build();

        Map<String, Object> input = Map.of(
                "messages", List.of(
                        Map.of("role", "user", "content", message)
                )
        );

        Flux<NodeOutput> stream = buildGraph.stream(input, config);
        
        return stream.map(nodeOutput -> {
            // Check if the output is a streaming type and handle accordingly
            if (nodeOutput instanceof StreamingOutput streamingOutput) {
                OutputType type = streamingOutput.getOutputType();
                
                // Handle different output types with appropriate event types
                switch (type) {
                    case AGENT_MODEL_STREAMING:
                        return "event: token\ndata: " + streamingOutput.message().getText() + "\n\n";
                    case AGENT_MODEL_FINISHED:
                        return "event: done\ndata: [DONE]\n\n";
                    case AGENT_TOOL_FINISHED:
                        return "event: tool_result\ndata: Tool execution completed\n\n";
                    case AGENT_HOOK_FINISHED:
                        return "event: hook\ndata: Hook execution completed\n\n";
                    default:
                        return "event: default\ndata: " + nodeOutput.state().value("output").toString() + "\n\n";
                }
            } else {
                return "event: default\ndata: " + nodeOutput.state().value("output").toString() + "\n\n";
            }
        })
        .onErrorReturn("event: error\ndata: Error occurred during streaming\n\n");
    }
}