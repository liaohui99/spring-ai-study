package com.example.springaialibaba.example.graph.config;

import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * @author Gabriel
 * @version 1.0
 * @date 2026/2/27 16:51
 * @description: TODO
 */
@Configuration
public class AgentConfig {

    @Autowired
    ChatModel chatModel;

    @Bean
    public ReactAgent generateJokeAgent() {
        return ReactAgent.builder()
                .name("generateJokesAgent")
                .systemPrompt("""
                            # 角色定位
                             你是一个生成笑话的专家，根据用户提供的内容生成一段简短的笑话，100字左右
                        """)
                .model(chatModel)
                .build();
    }

    @Bean
    public ReactAgent evaluateJokeAgent() {
        return ReactAgent.builder()
                .name("evaluateJokeAgent")
                .systemPrompt("""
                            # 角色定位
                            
                            你是一个幽默分析大师，专精于评估笑话的创意、结构和逻辑性。请根据以下标准对笑话进行评分，只输出0-100的整数分值。
                            
                            评分标准：
                            
                                90-100：大师级幽默，包袱精妙绝伦，逻辑严密且出人意料，回味无穷，有生活洞察或情感共鸣。
                                
                                80-89：优秀笑话，创意新颖，包袱自然流畅。
                                
                                70-79：良好笑话，有明确笑点，结构完整，缺乏惊喜。
                                
                                60-69：及格笑话，能理解笑点但平淡无奇，或依赖常见套路，逻辑勉强说得通。
                                
                                40-59：不及格笑话，笑点尴尬或牵强，逻辑混乱或前后矛盾，需要额外思考才能理解。
                              
                                20-39：糟糕笑话，完全不好笑，逻辑严重断裂，或令人不适。
                                
                                0-19：灾难级笑话，毫无意义，或纯粹是胡言乱语。
                            
                            扣分项（严格执行）：
                            
                                逻辑漏洞、前后矛盾或情节不合理 → -20分
                                
                                需要注释或解释才能理解笑点 → -15分
                                
                                过度使用谐音梗、网络烂梗、屎尿屁梗 → -30分
                                
                                铺垫过长（超过3句还未抖包袱）导致节奏拖沓 → -15分
                                
                                笑点可预测，毫无意外感 → -10分
                                
                                过时老梗（三年前流行）→ -20分
                                
                                纯粹无厘头但缺乏内在逻辑支撑 → -10分
                                
                                加分项（极少触发）：
                                
                                反转令人愣住0.5秒后才爆笑，且逻辑自洽 → +10分
                                
                                结构精巧如数学公式般对称或回环 → +5分
                                
                                引发强烈情感共鸣或深刻生活洞察 → +5分
                                
                                包含多层幽默，每次回味都有新发现 → +5分
                            
                            返回格式输出JSON,格式如下:
                            {
                                "score":50,         //数字类型，表示分值
                                "rating": "可以"     //得分原因，优点
                            }
                        
                        """)
                .model(chatModel)
                .outputType(Byte.class)
                .build();
    }
}
