package com.example.springaialibaba.example;

import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.RunnableConfig;
import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.alibaba.cloud.ai.graph.agent.hook.HookPosition;
import com.alibaba.cloud.ai.graph.agent.hook.ModelHook;
import com.alibaba.cloud.ai.graph.checkpoint.savers.MemorySaver;
import com.alibaba.cloud.ai.graph.exception.GraphRunnerException;
import com.alibaba.cloud.ai.graph.store.Store;
import com.alibaba.cloud.ai.graph.store.StoreItem;
import com.alibaba.cloud.ai.graph.store.StoreSearchRequest;
import com.alibaba.cloud.ai.graph.store.StoreSearchResult;
import com.alibaba.cloud.ai.graph.store.stores.MemoryStore;
import com.example.springaialibaba.tools.SearchTool;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.tool.function.FunctionToolCallback;

import java.util.*;
import java.util.concurrent.CompletableFuture;

/**
 * @author Gabriel
 * @version 1.0
 * @date 2026/2/10 11:24
 * @description: TODO
 */
public class MemoryStoreExample {

    ChatModel chatModel;

    FunctionToolCallback<String, String> toolCallback = FunctionToolCallback.builder("get_time", new SearchTool())
            .description("Obtain the current time")
            .inputType(String.class)
            .build();

    ReactAgent agent = ReactAgent.builder()
            .name("my_agent")
            .model(chatModel)
            .systemPrompt("你是一个专业的技术助手。请准确、简洁地回答问题。")
            .tools(toolCallback)
            .build();


    public void memoryStoreExample() throws GraphRunnerException {

        // MemoryStore 将数据保存到内存字典中。在生产环境中请使用基于数据库的存储实现
        MemoryStore store = new MemoryStore();

        String userId = "my-user";
        String applicationContext = "chitchat";
        List<String> namespace = List.of(userId, applicationContext);

        // 保存记忆
        Map<String, Object> memoryData = new HashMap<>();
        memoryData.put("rules", List.of(
                "用户喜欢简短直接的语言",
                "用户只说中文和Java"
        ));
        memoryData.put("my-key", "my-value");

        StoreItem item = StoreItem.of(namespace, "a-memory", memoryData);
        store.putItem(item);

        // 通过ID获取记忆
        Optional<StoreItem> retrievedItem = store.getItem(namespace, "a-memory");

        // 在此命名空间内搜索记忆，通过内容等价性过滤，按向量相似度排序
        StoreSearchRequest searchRequest = StoreSearchRequest.builder()
                .namespace(namespace)
                .query("用户喜欢")
                .build();
        StoreSearchResult storeSearchResult = store.searchItems(searchRequest);
        storeSearchResult.getItems().forEach(item2 -> {
            System.out.println("Memory key: " + item2.getKey());
            System.out.println("Memory value: " + item2.getValue());
        });
    }



    //长期记忆
    public void longTermMemory() throws GraphRunnerException {
        // 创建带有记忆拦截器的Agent
        ReactAgent agent = ReactAgent.builder()
                .name("memory_agent")
                .model(chatModel)
                .hooks(new LongTermMemoryInterceptor())
                .saver(new MemorySaver())
                .build();

        // 创建内存存储
        MemoryStore memoryStore = new MemoryStore();

        // 模拟数据，预先填充用户画像
        Map<String, Object> profileData = new HashMap<>();
        profileData.put("name", "王小明");
        profileData.put("age", 28);
        profileData.put("email", "wang@example.com");
        profileData.put("preferences", List.of("喜欢咖啡", "喜欢阅读"));

        StoreItem profileItem = StoreItem.of(List.of("user_profiles"), "user_001", profileData);
        memoryStore.putItem(profileItem);

        RunnableConfig config = RunnableConfig.builder()
                .threadId("session_001")
                .addMetadata("user_id", "user_001")
                .store(memoryStore)
                .build();

        // Agent会自动加载用户画像信息
        agent.invoke("请介绍一下我的信息。", config);
    }



    // 创建记忆拦截器
    class LongTermMemoryInterceptor extends ModelHook {
        @Override
        public String getName() {
            return "memory_interceptor";
        }


        @Override
        public HookPosition[] getHookPositions() {
            return new HookPosition[]{HookPosition.BEFORE_MODEL, HookPosition.AFTER_MODEL};
        }

        @Override
        public CompletableFuture<Map<String, Object>> beforeModel(OverAllState state, RunnableConfig config) {
            // 从配置中获取用户ID
            String userId = (String) config.metadata("user_id").orElse(null);
            if (userId == null) {
                return CompletableFuture.completedFuture(Map.of());
            }

            Store store = config.store();
            // 从记忆存储中加载用户画像
            Optional<StoreItem> itemOpt = store.getItem(List.of("user_profiles"), userId);
            if (itemOpt.isPresent()) {
                Map<String, Object> profile = itemOpt.get().getValue();

                // 将用户上下文注入系统消息
                String userContext = String.format(
                        "用户信息：姓名=%s, 年龄=%s, 邮箱=%s, 偏好=%s",
                        profile.get("name"),
                        profile.get("age"),
                        profile.get("email"),
                        profile.get("preferences")
                );

                // 获取消息列表
                List<Message> messages = (List<Message>) state.value("messages").orElse(new ArrayList<>());
                List<Message> newMessages = new ArrayList<>();

                // 查找是否已存在 SystemMessage
                SystemMessage existingSystemMessage = null;
                int systemMessageIndex = -1;
                for (int i = 0; i < messages.size(); i++) {
                    Message msg = messages.get(i);
                    if (msg instanceof SystemMessage) {
                        existingSystemMessage = (SystemMessage) msg;
                        systemMessageIndex = i;
                        break;
                    }
                }

                // 如果找到 SystemMessage，更新它；否则创建新的
                SystemMessage enhancedSystemMessage;
                if (existingSystemMessage != null) {
                    // 更新现有的 SystemMessage
                    enhancedSystemMessage = new SystemMessage(
                            existingSystemMessage.getText() + "\n" + userContext
                    );
                } else {
                    // 创建新的 SystemMessage
                    enhancedSystemMessage = new SystemMessage(userContext);
                }

                // 构建新的消息列表
                if (systemMessageIndex >= 0) {
                    // 如果找到了 SystemMessage，替换它
                    for (int i = 0; i < messages.size(); i++) {
                        if (i == systemMessageIndex) {
                            newMessages.add(enhancedSystemMessage);
                        } else {
                            newMessages.add(messages.get(i));
                        }
                    }
                } else {
                    // 如果没有找到 SystemMessage，在开头添加新的
                    newMessages.add(enhancedSystemMessage);
                    newMessages.addAll(messages);
                }

                return CompletableFuture.completedFuture(Map.of("messages", newMessages));
            }

            return CompletableFuture.completedFuture(Map.of());
        }

        @Override
        public CompletableFuture<Map<String, Object>> afterModel(OverAllState state, RunnableConfig config) {
            // 可以在这里实现对话后的记忆保存逻辑
            return CompletableFuture.completedFuture(Map.of());
        }
    }

}
