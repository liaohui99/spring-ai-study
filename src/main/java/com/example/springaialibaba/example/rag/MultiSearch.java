package com.example.springaialibaba.example.rag;

import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.alibaba.cloud.ai.graph.exception.GraphRunnerException;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.document.Document;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.function.FunctionToolCallback;
import org.springframework.ai.vectorstore.VectorStore;

import java.util.List;
import java.util.stream.Collectors;

/**
 * @author Gabriel
 * @version 1.0
 * @date 2026/2/24 14:34
 * @description: TODO
 */
public class MultiSearch {
    private final VectorStore vectorStore;

    public MultiSearch(VectorStore vectorStore) {
        this.vectorStore = vectorStore;
    }

    public record Request(String query) {
    }

    public record Response(String content) {
    }

    void test(ChatModel chatModel) throws GraphRunnerException {
        WebSearchTool webSearchTool = new WebSearchTool();
        DatabaseQueryTool dbQueryTool = new DatabaseQueryTool();
        DocumentSearchTool docSearchTool = new DocumentSearchTool(vectorStore);

        ToolCallback webSearchCallback = FunctionToolCallback.builder("web_search",
                        webSearchTool::search)
                .description("搜索互联网以获取最新信息")
                .inputType(WebSearchTool.Request.class)
                .build();

        ToolCallback databaseQueryCallback = FunctionToolCallback.builder("database_query",
                        dbQueryTool::query)
                .description("查询内部数据库")
                .inputType(DatabaseQueryTool.Request.class)
                .build();

        ToolCallback documentSearchCallback = FunctionToolCallback.builder("document_search",
                        docSearchTool::search)
                .description("搜索文档库")
                .inputType(DocumentSearchTool.Request.class)
                .build();

        // Agent可以访问多个检索源
        ReactAgent multiSourceAgent = ReactAgent.builder()
                .name("multi_source_rag_agent")
                .model(chatModel)
                .instruction("""
                            你可以访问多个信息源：
                            1. web_search - 用于最新的互联网信息
                            2. database_query - 用于内部数据
                            3. document_search - 用于文档库
                            根据问题选择最合适的工具。
                        """)


                .tools(webSearchCallback, databaseQueryCallback, documentSearchCallback)
                .build();

        multiSourceAgent.invoke("比较我们的产品文档中的功能和最新的市场趋势");
    }


}

class WebSearchTool {
    public record Request(String query) {
    }

    public record Response(String content) {
    }

    public Response search(Request request) {
        return new Response("从网络搜索到的信息: " + request.query());
    }
}

class DatabaseQueryTool {
    public record Request(String query) {
    }

    public record Response(String content) {
    }

    public Response query(Request request) {
        return new Response("从数据库查询到的信息: " + request.query());
    }
}



