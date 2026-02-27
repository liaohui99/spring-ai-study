package com.example.springaialibaba.config;

import com.example.springaialibaba.tools.TimeTool;
import com.example.springaialibaba.tools.UserLocationTool;
import com.example.springaialibaba.tools.WeatherTool;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.function.FunctionToolCallback;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * @author Gabriel
 * @version 1.0
 * @date 2026/2/9 17:11
 * @description: TODO
 */
@Configuration
public class ToolsConfig {

    @Bean
    public ToolCallback weatherToolCallBack(WeatherTool weatherTool){
        return FunctionToolCallback.builder("get_weather", weatherTool)
                .description("Get weather for a given city")
                .inputType(String.class)
                .build();
    }

    @Bean
    public ToolCallback timeToolCallBack(TimeTool timeTool){
        return FunctionToolCallback.builder("get_time", timeTool)
                .description("Obtain the current time")
                .inputType(String.class)
                .build();
    }

    @Bean
    public ToolCallback userLocationToolCallBack(UserLocationTool userLocationTool){
        return FunctionToolCallback.builder("get_user_local", userLocationTool)
                .description("Get the user's current location")
                .inputType(String.class)
                .build();
    }








}
