package com.example.springaialibaba.example.rag;

import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.alibaba.cloud.ai.graph.exception.GraphRunnerException;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.document.Document;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.function.FunctionToolCallback;
import org.springframework.ai.vectorstore.VectorStore;

import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * @author Gabriel
 * @version 1.0
 * @date 2026/2/24 14:32
 * @description: TODO
 */
public class DocumentSearchTool {
    private final VectorStore vectorStore;

    public DocumentSearchTool(VectorStore vectorStore) {
        this.vectorStore = vectorStore;
    }

    public record Request(String query) {}
    public record Response(String content) {}

    public Response search(Request request) {
        // 从向量存储检索相关文档
        List<Document> docs = vectorStore.similaritySearch(request.query());

        // 合并文档内容
        String combinedContent = docs.stream()
                .map(Document::getText)
                .collect(Collectors.joining(""));

        return new Response(combinedContent);
    }

    public  void main(ChatModel chatModel) throws GraphRunnerException {
        DocumentSearchTool searchTool = new DocumentSearchTool(vectorStore);

        // 创建工具回调
        ToolCallback searchCallback = FunctionToolCallback.builder("search_documents",searchTool::search)
                .description("搜索文档以查找相关信息")
                .inputType(DocumentSearchTool.Request.class)
                .build();

        // 创建带有检索工具的Agent
        ReactAgent ragAgent = ReactAgent.builder()
                .name("rag_agent")
                .model(chatModel)
                .instruction("你是一个智能助手。当需要查找信息时，使用search_documents工具。" +
                        "基于检索到的信息回答用户的问题，并引用相关片段。")
                .tools(searchCallback)
                .build();

        // Agent会自动决定何时调用检索工具
        ragAgent.invoke("Spring AI Alibaba支持哪些向量数据库？");
    }
}
