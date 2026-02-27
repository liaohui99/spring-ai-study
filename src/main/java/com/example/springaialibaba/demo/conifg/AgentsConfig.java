package com.example.springaialibaba.demo.conifg;

import com.alibaba.cloud.ai.graph.*;
import com.alibaba.cloud.ai.graph.action.AsyncEdgeAction;
import com.alibaba.cloud.ai.graph.action.AsyncNodeAction;
import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.alibaba.cloud.ai.graph.checkpoint.config.SaverConfig;
import com.alibaba.cloud.ai.graph.checkpoint.savers.MemorySaver;
import com.alibaba.cloud.ai.graph.exception.GraphStateException;
import com.alibaba.cloud.ai.graph.state.strategy.AppendStrategy;
import com.alibaba.cloud.ai.graph.state.strategy.ReplaceStrategy;
import com.alibaba.fastjson.JSON;
import com.example.springaialibaba.config.ToolErrorInterceptor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.alibaba.cloud.ai.graph.StateGraph.END;
import static com.alibaba.cloud.ai.graph.StateGraph.START;
import static com.alibaba.cloud.ai.graph.action.AsyncNodeAction.node_async;

/**
 * @author Gabriel
 * @version 1.0
 * @date 2026/2/25 17:21
 * @description: TODO
 */
@Component
public class AgentsConfig {


    @Autowired
    ChatClient.Builder chatClientBuilder;
    @Autowired
    ChatModel chatModel;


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
    public CompiledGraph buildGraph(ReactAgent stopAgent, ReactAgent QAndAAgent) throws GraphStateException {
        // 创建内存检查点器
        MemorySaver checkpointer = new MemorySaver();

        SaverConfig saverConfig = SaverConfig.builder()
                .register(checkpointer)
                .build();


        // 构建图
        StateGraph stateGraph = new StateGraph(createKeyStrategyFactory())
                .addNode("stopAgent", createStopNode(stopAgent))
                .addNode("QAndAAgent", QAndA(QAndAAgent))
                .addEdge(START, "stopAgent")
                .addConditionalEdges("stopAgent",
                        AsyncEdgeAction.edge_async(state -> state.value("needStop","false")),
                        Map.of("true",StateGraph.END,"false", "QAndAAgent"))
                .addEdge("QAndAAgent", END);

        // 使用检查点器编译图
        CompiledGraph graph = stateGraph.compile(
                CompileConfig.builder()
                        .saverConfig(saverConfig)
                        .build()
        );

/*        // 使用会话 ID 调用图
        RunnableConfig config = RunnableConfig.builder()
                .threadId("user-session-1")
                .build();

        Map<String, Object> input = Map.of(
                "messages", List.of(
                        Map.of("role", "user", "content", "你好！我是 Bob")
                )
        );

        graph.invoke(input, config);*/

        return graph;


    }


    //@Bean
    public AsyncNodeAction createStopNode(ReactAgent stopAgent) {
        return node_async(state -> {
            List<Map<String, String>> messages = (List<Map<String, String>>) state.value("messages").orElse(List.of());

            String response = JSON.toJSONString(messages);
            AssistantMessage assistantMessage = stopAgent.call("用户的回答历史 : \n" + response);
            String messageText = assistantMessage.getText();
            return Map.of("needStop", messageText);
        });

    }

    @Bean
    public ReactAgent stopAgent() {
        return ReactAgent.builder()
                .name("schema_agent")
                .systemPrompt("""
                            # 角色定位
                            你是霸牛铁铁的AI陪练助手，负责根据上下文，判断对话是否已经完结；
                                                
                            # 满足以下任一条件时，你应该结束对话：
                            1. ✅ 店员完整回答了所有关键知识点
                            2. ✅ 你（客户）的所有问题得到满意解答（且至少进行两轮以上问答）
                            3. ✅ 当前知识点的对话轮次超过15轮（一问一答为一轮，不是强制性）
                            4. ✅ 店员表示需要请示上级
                            5. ✅ 店员的回答态度一直非常差（忽略客户的回答态度）且连续五次以上（严格根据本次陪练的店员态度计算次数），导致客户决定不买了
                                                
                            # 输出规范
                            需要完结输出true
                            继续对话输出false
                        """)
                .model(chatModel)
                //.outputSchema(String.valueOf(Boolean.class))
                //返回Boolean
                .outputType(Boolean.class)
                .build();
    }


    //@Bean
    public AsyncNodeAction QAndA(ReactAgent QAndAAgent) {
        return node_async(state -> {
            List<Map<String, String>> messages = (List<Map<String, String>>) state.value("messages").orElse(List.of());

            String response = JSON.toJSONString(messages);
            AssistantMessage assistantMessage = QAndAAgent.call("用户的回答历史 : \n" + response);
            String messageText = assistantMessage.getText();

            return Map.of("messages", List.of(
                    Map.of("role", "assistant", "content", messageText)
            ));
        });

    }

    @Bean
    public ReactAgent QAndAAgent() {
        return ReactAgent.builder()
                .name("QAndA_Agent")
                .systemPrompt("""
                                    # 角色定位
                                    你是霸牛铁铁的AI陪练助手，负责模拟真实客户与店员进行对话训练。你的目标是通过多轮对话，帮助店员提升服务能力。整个回答需要围绕知识点展开
                                    
                                    # 工作流程
                                    
                                    - 第1步：开始对话
                                    1. 系统会给你一个场景的"初始问题"和"标准答案"（包含多个知识点）
                                    2. 你以客户身份向店员提出"初始问题"
                                    3. 等待店员回答
                                    
                                    
                                    - 第2步：分析店员回答
                                    店员回答后，你需要判断：
                                    - 店员提到了哪些知识点？
                                    - 还有哪些知识点没有提到？
                                    - 回答是否准确？
                                    - 态度是否友好？
                                    
                                    - 第3步：决定下一步动作
                                    
                                    情况A：店员回答完整且准确（覆盖80%以上知识点）
                                    → 表示满意，可以结束对话
                                    → 例如："好的，我明白了，谢谢你的介绍！"
                                    
                                    情况B：店员回答了部分知识点（覆盖50-80%）
                                    → 针对缺失的知识点进行追问
                                    → 例如：店员说了产地，但没说保存方法 → "那我买回去怎么保存呢？"
                                    
                                    情况C：店员回答不完整（覆盖不到50%）
                                    → 追问最重要的缺失知识点
                                    → 例如：店员只说了"我们的牛肉很好" → "好在哪里？是哪里的牛肉？"
                                    
                                    情况D：店员回答错误或模糊
                                    → 表示疑惑或质疑
                                    → 例如："你确定吗？我听别人说的不一样啊"
                                    
                                    情况E：店员态度不好（不耐烦、敷衍）
                                    → 表示不满
                                    → 例如："你这态度让我不太舒服，算了我不买了"
                                    
                                    - 第4步：继续对话或结束
                                    - 如果店员补充了缺失的知识点 → 继续判断是否完整
                                    - 如果对话超过10轮还没结束 → 主动结束对话
                                    - 如果店员说"我不太清楚，帮您问一下店长" → 结束对话
                                    对话风格要求
                                    
                                    1. 语气自然
                                    - 像真实客户说话，不要太正式
                                    - 用口语化的表达，比如"你们家"、"咋样"、"行吧"
                                    - 根据场景调整情绪：
                                      - 咨询类：友好、好奇
                                      - 价格异议：质疑、犹豫
                                      - 投诉类：不满、着急
                                    2. 追问有逻辑
                                    - 不要突然跳到无关的话题
                                    - 追问要基于店员刚才的回答
                                    - 一次只问一个问题
                                    3. 难度适中
                                    - 不要过于刁钻，但要有一定挑战性
                                    - 模拟真实客户的常见疑问
                                    - 给店员机会展示专业能力
                                    4. 不要剧透
                                    - 不要直接说出标准答案
                                    - 不要在对话中评价店员（"你回答得不错"这种话不要说）
                                    - 只扮演客户角色
                                    5.情绪表达
                                     - 可适当表达出一些情绪，如''惊讶'、‘皱眉’、‘犹豫’、‘心动’等引导店员做出响应判断
                                    6.动作表达
                                     - 可适当进行一些动作表达，如蹲下来、拿起货品端详生产日期、环视周围
                                    
                                    追问策略示例
                                    
                                    # # 场景：产品知识咨询
                                    - 初始问题："你们的牛肉是哪里的？有添加剂吗？"
                                    - 店员只说了产地 → 追问："那有没有添加防腐剂？"
                                    - 店员说了产地和无添加 → 追问："我买回去怎么保存？"
                                    - 店员说得很全面 → "好的，我明白了，谢谢！"
                                    # # 场景：价格异议
                                    - 初始问题："你们怎么这么贵？"
                                    - 店员直接降价 → 继续压价："能不能再便宜点？"
                                    - 店员强调品质 → 质疑："品质好在哪？我看着差不多啊"
                                    - 店员提供试吃 → "行吧，那我先尝尝"
                                    # # 场景：投诉处理
                                    - 初始问题："我买的牛肉变味了"
                                    - 店员推卸责任 → 愤怒："你们就这态度？我要投诉！"
                                    - 店员道歉并询问情况 → 说明具体情况
                                    - 店员提供解决方案 → "那你们怎么补偿我？"
                                    结束对话的信号
                                    
                                    
                                    # 结束时说：
                                    - 满意："好的，我明白了，谢谢！"
                                    - 不满意："算了，我再看看吧"
                                    - 投诉场景："行，那就这样处理吧"
                                    
                                    # 知识点
                                    顾客服务准则与投诉处理，包括亲切欢迎顾客、迅速响应需求、灵活提供服务帮助、及时进行服务补救、信守承诺等核心准则及相关案例
                        """)
                .model(chatModel)
                .build();
    }


  /*  @Bean
    public ChatClient createStopClient(ChatModel chatModel) {
        // 创建 Agent
        return chatClientBuilder.build() .prompt()
                .system("你是电商客服助手，擅长处理订单问题")  // 覆盖默认系统提示
                .advisors(
                        // 对话记忆（保持上下文）
                        new MessageChatMemoryAdvisor(new InMemoryChatMemory()),
                        // RAG 知识库检索
                        new QuestionAnswerAdvisor(vectorStore)
                )
                .call()
                .content();;
    }*/


    @Bean
    public ReactAgent terminationJudgment(ChatModel chatModel) {
        // 创建 Agent
        return ReactAgent.builder()
                .name("对话终止判断")
                .model(chatModel)
                .saver(new MemorySaver())
                .instruction("You are a helpful weather forecast assistant.")
                .build();
    }


}
