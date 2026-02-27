package com.example.springaialibaba.example;

import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.alibaba.cloud.ai.graph.checkpoint.savers.MemorySaver;
import com.alibaba.cloud.ai.graph.exception.GraphRunnerException;
import com.example.springaialibaba.tools.SearchTool;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.converter.BeanOutputConverter;
import org.springframework.ai.tool.function.FunctionToolCallback;

import java.io.DataOutput;

/**
 * @author Gabriel
 * @version 1.0
 * @date 2026/2/10 11:24
 * @description: TODO
 */
public class OutPutExample {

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


    public void beanOutputConverter() throws GraphRunnerException {
        // 使用 BeanOutputConverter 生成 outputSchema
        BeanOutputConverter<ContactInfo> outputConverter = new BeanOutputConverter<>(ContactInfo.class);
        String format = outputConverter.getFormat();

        ReactAgent agent = ReactAgent.builder()
                .name("contact_extractor")
                .model(chatModel)
                .outputSchema(format)
                .build();

        AssistantMessage result = agent.call(
                "从以下信息提取联系方式：张三，zhangsan@example.com，(555) 123-4567"
        );

        System.out.println(result.getText());
        // 输出: {"name": "张三", "email": "zhangsan@example.com", "phone": "(555) 123-4567"}
    }

    /*   outputType vs outputSchema：
       outputType: 更简洁，直接传入 Java 类，框架自动处理（推荐）
       outputSchema: 需要手动使用 BeanOutputConverter 生成 schema，或提供自定义字符串，提供更多控制
   */
    //outputType
    public void outputType() throws GraphRunnerException {
        // 直接使用 outputType，框架会自动处理 schema 转换
        ReactAgent agent = ReactAgent.builder()
                .name("contact_extractor")
                .model(chatModel)
                .outputType(ContactInfo.class)
                .saver(new MemorySaver())
                .build();

        AssistantMessage result = agent.call(
                "从以下信息提取联系方式：张三，zhangsan@example.com，(555) 123-4567"
        );

        System.out.println(result.getText());
        // 输出: {"name": "张三", "email": "zhangsan@example.com", "phone": "(555) 123-4567"}


    }

    //Try-Catch 模式
    public void tryCatch() throws GraphRunnerException {
        ReactAgent agent = ReactAgent.builder()
                .name("data_extractor")
                .model(chatModel)
                .outputType(DataOutput.class)
                .build();
        AssistantMessage result = null;
        try {
            result = agent.call("提取数据");
            ObjectMapper mapper = new ObjectMapper();
            DataOutput data = mapper.readValue(result.getText(), DataOutput.class);
            // 处理数据
        } catch (JsonProcessingException e) {
            System.err.println("JSON解析失败: " + e.getMessage());
            System.err.println("原始输出: " + result.getText());
            // 回退处理
        }
    }


    // 定义输出类型
    public static class ContactInfo {
        private String name;
        private String email;
        private String phone;

        // Getters and Setters
        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public String getEmail() {
            return email;
        }

        public void setEmail(String email) {
            this.email = email;
        }

        public String getPhone() {
            return phone;
        }

        public void setPhone(String phone) {
            this.phone = phone;
        }
    }
}
