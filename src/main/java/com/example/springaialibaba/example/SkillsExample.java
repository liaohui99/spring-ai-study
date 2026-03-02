package com.example.springaialibaba.example;

import com.alibaba.cloud.ai.agent.python.tool.PythonTool;
import com.alibaba.cloud.ai.graph.advisors.SkillPromptAugmentAdvisor;
import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.alibaba.cloud.ai.graph.agent.hook.shelltool.ShellToolAgentHook;
import com.alibaba.cloud.ai.graph.agent.hook.skills.SkillsAgentHook;
import com.alibaba.cloud.ai.graph.agent.tools.ShellTool2;
import com.alibaba.cloud.ai.graph.checkpoint.savers.MemorySaver;
import com.alibaba.cloud.ai.graph.exception.GraphRunnerException;
import com.alibaba.cloud.ai.graph.skills.registry.SkillRegistry;
import com.alibaba.cloud.ai.graph.skills.registry.classpath.ClasspathSkillRegistry;
import com.alibaba.cloud.ai.graph.skills.registry.filesystem.FileSystemSkillRegistry;
import com.example.springaialibaba.tools.SearchTool;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.SystemPromptTemplate;
import org.springframework.ai.tool.function.FunctionToolCallback;

import java.util.List;

/**
 * @author Gabriel
 * @version 1.0
 * @date 2026/2/10 11:24
 * @description: TODO
 */
public class SkillsExample {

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


    //加载技能
    public void loadSkills() throws GraphRunnerException {
        SkillRegistry registry = FileSystemSkillRegistry.builder()
                .projectSkillsDirectory(System.getProperty("user.dir") + "/skills")
                .build();

        SkillsAgentHook hook = SkillsAgentHook.builder()
                .skillRegistry(registry)
                .build();

        ReactAgent agent = ReactAgent.builder()
                .name("skills-agent")
                .model(chatModel)
                .saver(new MemorySaver())
                .hooks(List.of(hook))
                .build();

        agent.call("请介绍你有哪些技能");


        SkillsAgentHook hook2 = SkillsAgentHook.builder()
                .skillRegistry(registry)
                .autoReload(true)//自动重载技能
                .build();
        //每次 Agent 执行前会调用 registry.reload()（若实现支持；不支持则抛 UnsupportedOperationException，Hook 会捕获并打 debug 日志）。

    }


    //ClasspathSkillRegistry
    public void classpathSkillRegistry() throws GraphRunnerException {
        SkillRegistry registry = ClasspathSkillRegistry.builder()
                .classpathPath("skills")
                .build();

        SkillsAgentHook hook = SkillsAgentHook.builder()
                .skillRegistry(registry)
                .build();

        ReactAgent agent = ReactAgent.builder()
                .name("skills-agent")
                .model(chatModel)
                .hooks(List.of(hook))
                .build();
    }

    //完整集成示例（Skills + Python + Shell）
    public void fullIntegrationExample() throws GraphRunnerException {


        // 1. 技能注册表：从 classpath:skills 加载（如 src/main/resources/skills/）
        SkillRegistry registry = ClasspathSkillRegistry.builder()
                .classpathPath("skills")
                .build();

        // 2. Skills Hook：注册 read_skill 工具并注入技能列表到系统提示
        SkillsAgentHook skillsHook = SkillsAgentHook.builder()
                .skillRegistry(registry)
                .build();

        // 3. Shell Hook：提供 Shell 命令执行（工作目录可指定，如当前工程目录）
        ShellToolAgentHook shellHook = ShellToolAgentHook.builder()
                .shellTool2(ShellTool2.builder(System.getProperty("user.dir")).build())
                .build();

        // 4. 构建 Agent：同时挂载 Skills Hook、Shell Hook 和 Python 工具
        ReactAgent agent = ReactAgent.builder()
                .name("skills-integration-agent")
                .model(chatModel)
                .saver(new MemorySaver())
                //.tools(PythonTool.createPythonToolCallback(PythonTool.DESCRIPTION))
                .hooks(List.of(skillsHook, shellHook))
                .enableLogging(true)
                .build();

        // 5. 调用示例：用户请求处理技能目录下的文件时，模型可先 read_skill 再按技能说明调用 Python/Shell
        String skillFilePath = "/path/to/skills/pdf-extractor/saa-roadmap.pdf"; // 实际路径来自技能目录或 hook.listSkills()
        AssistantMessage response = agent.call("请从 " + skillFilePath + " 文件中提取关键信息。");

    }

    //用户级与项目级目录
    public void userAndProjectSkillRegistry() throws GraphRunnerException {
        SkillRegistry registry = FileSystemSkillRegistry.builder()
                .userSkillsDirectory("/home/user/saa/skills")
                .projectSkillsDirectory("/app/project/skills")
                .build();

        SkillsAgentHook hook = SkillsAgentHook.builder()
                .skillRegistry(registry)
                .build();

        ReactAgent agent = ReactAgent.builder()
                .name("skills-agent")
                .model(chatModel)
                .hooks(List.of(hook))
                .build();

    }


    /*    自定义系统提示模板
        SAA 框架内置了 Skill Prompt 模板，用来引导实现 Skill 的渐进式披露。用户可结合自己系统的 Skill 组织方式定制 Prompt 模板。
        */
    public void customSystemPromptTemplate() throws GraphRunnerException {
        SystemPromptTemplate customTemplate = SystemPromptTemplate.builder()
                .template("## 可用技能\n{skills_list}\n\n## 加载说明\n{skills_load_instructions}")
                .build();

        FileSystemSkillRegistry registry = FileSystemSkillRegistry.builder()
                .projectSkillsDirectory("./skills")
                .systemPromptTemplate(customTemplate)
                .build();
    }


    //在 Graph 中使用 Skills
    public void useSkillsInGraph() throws GraphRunnerException {
        // 方式一：指定技能目录（字符串路径），Advisor 内部创建 FileSystemSkillRegistry
        SkillPromptAugmentAdvisor skillAdvisor = SkillPromptAugmentAdvisor.builder()
                .projectSkillsDirectory("./skills") // 或绝对路径 /path/to/skills
                // .userSkillsDirectory("~/saa/skills") // 可选，默认 ~/saa/skills
                .lazyLoad(false) // 可选，true 则首次请求时再加载技能
                .build();

        ChatClient chatClient = ChatClient.builder(chatModel)
                .defaultAdvisors(skillAdvisor)
                .build();

        // 调用时系统提示中会包含可用技能列表
        String response = chatClient.prompt()
                .user("请介绍你有哪些技能")
                .call()
                .content();

        //使用已有 SkillRegistry 构建 SkillPromptAugmentAdvisor
        SkillRegistry registry = FileSystemSkillRegistry.builder()
                .projectSkillsDirectory("./skills")
                .build();

        SkillPromptAugmentAdvisor skillAdvisor2 = SkillPromptAugmentAdvisor.builder()
                .skillRegistry(registry)
                .build();

        ChatClient chatClient2 = ChatClient.builder(chatModel)
                .defaultAdvisors(skillAdvisor)
                .build();


    }


}
