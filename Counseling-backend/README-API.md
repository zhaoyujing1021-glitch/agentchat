# API Key 配置与使用说明

本项目使用 [Spring AI](https://docs.spring.io/spring-ai/reference/) 对接 **DeepSeek 官方**（`https://api.deepseek.com`）
提供的 OpenAI 兼容接口，默认模型为 `deepseek-chat`。

> 也可以改用 **SiliconFlow（硅基流动）**：把 `base-url` 改为 `https://api.siliconflow.cn`、
> `model` 改为 `deepseek-ai/DeepSeek-V3`，并换成硅基流动的 Key。
> **三样必须同时来自同一家服务商**，混用一定会 401 / 404。

为避免 API Key 被提交到 GitHub，Key **不再写在 `application.yml` 里**，而是放在一个被 `.gitignore` 忽略的独立私密文件
`application-secret.yml` 中。

---

## 一、涉及的文件

| 文件 | 是否提交 Git | 作用 |
| --- | --- | --- |
| `src/main/resources/application.yml` | ✅ 提交 | 主配置：数据库、端口、JWT、AI 的 `base-url` / `model` 等**非敏感**内容；通过 `spring.config.import` 引入私密文件 |
| `src/main/resources/application-secret.yml.example` | ✅ 提交 | 模板文件，供大家复制 |
| `src/main/resources/application-secret.yml` | ❌ **不提交** | 真实的 API Key 存放处，已加入 `.gitignore` |

> ⚠️ `target/classes/application.yml` 是 Maven 编译时从 `src/main/resources/` 复制过去的构建产物
> （`target/` 整个目录已在 `.gitignore` 中），不需要手工修改；重新编译后会自动生成。

---

## 二、第一次使用（三步）

### 1. 申请 API Key

到 [DeepSeek 开放平台](https://platform.deepseek.com/) 注册并在「API keys」页面创建一个 Key（形如 `sk-xxxxxxxx`）。

### 2. 复制模板并填入 Key

在 `src/main/resources/` 目录下：

```powershell
# Windows PowerShell
Copy-Item src/main/resources/application-secret.yml.example src/main/resources/application-secret.yml
```

也可以用 IDE 直接复制粘贴文件。然后把 `application-secret.yml` 里的值改成你的真实 Key：

```yaml
spring:
  ai:
    openai:
      api-key: sk-你的真实Key
```

### 3. 启动项目验证

```powershell
mvn spring-boot:run
```

如果启动日志里没有报 `OpenAI API key must be set` 之类的错误，说明配置已生效。

---

## 三、另一种方式：使用环境变量（推荐用于服务器 / CI）

`application-secret.yml` 中写的是 `${DEEPSEEK_API_KEY:占位值}`，
所以只要设置了环境变量 `DEEPSEEK_API_KEY`，就会优先使用环境变量的值，文件里的值不再起作用。

```powershell
# Windows PowerShell（只对当前窗口生效）
$env:DEEPSEEK_API_KEY = "sk-你的真实Key"
mvn spring-boot:run
```

```bash
# Linux / macOS
export DEEPSEEK_API_KEY="sk-你的真实Key"
mvn spring-boot:run
```

IntelliJ IDEA：`Run → Edit Configurations → Environment variables` 里添加 `DEEPSEEK_API_KEY`。

---

## 四、配置是怎么被读到的

`application.yml` 中：

```yaml
spring:
  config:
    import: optional:classpath:application-secret.yml
```

- `spring.config.import`：把 `application-secret.yml` 合并进主配置。
  **被导入的文件优先级更高**，所以即使主文件里写了 `api-key`，也会被私密文件覆盖。
- `optional:` 前缀：文件不存在也不会启动失败。这样刚 `clone` 项目、还没配置 Key 的人依然能跑起项目
  （只是调用 AI 接口时会失败），不会一上来就报配置缺失。

`application.yml` 中保留的 AI 非敏感配置：

```yaml
spring:
  ai:
    openai:
      base-url: https://api.deepseek.com
      chat:
        options:
          model: deepseek-chat
          tool-calling:
            enabled: true
```

> `base-url` 与 `model` 请直接写**字面量**，不要写成 `${AI_BASE_URL:...}` 这类占位符：
> 一旦环境里存在同名变量，它就会把地址悄悄覆盖回去，看起来就像"配置改不动"。

---

## 五、在代码中如何使用这个 API

Spring AI 的 OpenAI starter 会自动读取上面的配置（`api-key`、`base-url`、`model`），
业务代码里**不需要再写 Key**，只要注入 `ChatClient` 或 `ChatModel` 即可。

### 1. 注册一个 `ChatClient` Bean

Spring AI 只自动提供 `ChatClient.Builder`，建议在 `config` 包下加一个配置类（类名示例：`AiConfig`）：

```java
package org.example.counseling_backend.config;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AiConfig {

    /** Bean 名称即 "open-ai"，对应 PsychologicalSupportService 中的 @Qualifier("open-ai") */
    @Bean("open-ai")
    public ChatClient chatClient(ChatClient.Builder builder) {
        return builder
                .defaultSystem("你是一名专业、温暖的心理咨询助手，请用中文回答，并注意情绪安抚。")
                .build();
    }
}
```

> 说明：现有 `AiService/PsychologicalSupportService` 中的字段
> `@Qualifier("open-ai") private ChatClient chatClient;` 目前**没有 `@Autowired`，也没有对应的 Bean**，
> 加上上面的配置类并补上 `@Autowired` 后才能真正注入使用。

### 2. 一次性调用（阻塞式）

```java
@Service
public class DemoService {

    @Autowired
    @Qualifier("open-ai")
    private ChatClient chatClient;

    public String ask(String question) {
        return chatClient.prompt()
                .user(question)                 // 用户消息
                .call()                         // 发起请求
                .content();                     // 取文本结果
    }
}
```

### 3. 流式调用（SSE，本项目的使用方式）

```java
public Flux<String> stream(String userMessage) {
    return chatClient.prompt()
            .user(userMessage)
            .stream()                           // 流式返回
            .content();                         // Flux<String> 文本增量
}
```

`PsychologicalSupportService#streamPsychologicalChat` 目前只做了「保存用户消息 + 结束流」，
接入大模型时把上面的流拼进去即可，例如：

```java
return chatClient.prompt()
        .user(userMessage)
        .stream()
        .content()
        .doOnNext(chunk -> { /* 可选：把 AI 回复分块落库 */ })
        .doOnComplete(() -> { /* 可选：保存完整的 AI 回复 */ });
```

### 4. 接口调用示例（后端已提供的 SSE 端点）

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| POST | `/api/psychological-chat/session/start` | 开启会话 |
| POST | `/api/psychological-chat/stream` | 流式对话（`text/event-stream`） |

```bash
# 注意：两个接口都需要登录后拿到的 JWT
curl -N -X POST "http://localhost:1236/api/psychological-chat/stream" \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer <你的token>" \
  -d '{"sessionId":"session_1","userMessage":"我最近压力很大"}'
```

---

## 六、安全注意事项

1. **永远不要**把真实 Key 写进 `application.yml`、Java 代码、测试用例或提交记录。
2. 提交前可以确认私密文件确实被忽略：

   ```powershell
   git check-ignore -v src/main/resources/application-secret.yml
   ```

   有输出（显示匹配到的 `.gitignore` 规则）即表示不会被提交。

3. 如果 Key 已经不小心推到过 GitHub：
   - 立刻去 SiliconFlow 控制台**删除/重置**该 Key（历史提交删不掉，Key 必须作废）；
   - 再清理 git 历史（`git filter-repo` 或 BFG），避免旧 Key 继续留在仓库里。
4. 数据库密码、`jwt.secret` 同样属于敏感信息，正式部署时也建议迁移到
   `application-secret.yml` 或环境变量中。

---

## 七、常见问题

| 现象 | 原因 / 解决 |
| --- | --- |
| 启动报 `OpenAI API key must be set` | 没有 `application-secret.yml`，或里面 `api-key` 为空。复制模板并填 Key。 |
| 401 / `Invalid token` | Key 错误或已失效，重新生成；注意不要带多余空格或引号。 |
| 模型不存在 / 404 | `spring.ai.openai.chat.options.model` 与该平台支持的模型名不一致，去控制台核对。 |
| 请求超时、连接失败 | 检查 `base-url`（当前为 `https://api.deepseek.com`）和网络/代理。 |
| 改了配置没生效 | `target/classes/` 里仍是旧文件，执行 `mvn clean compile` 或 IDE 的 Rebuild Project。 |
| 请求地址总是变回 `api.siliconflow.cn` | ① `base-url` 用了 `${AI_BASE_URL:...}` 占位符，环境变量/启动参数里存在 `AI_BASE_URL`；② 改的是 `target/classes/` 里的副本，重新构建就被 `src/main/resources/` 覆盖；③ 进程没重启。参考下文「八」。 |

---

## 八、为什么"改了 base-url 又变回去"

Spring AI 最终请求的地址来自 `spring.ai.openai.base-url`（默认再拼上 `/v1/chat/completions`）。
配置优先级从高到低：**命令行参数 > 环境变量 > `application-secret.yml` > `application.yml`**。
""改完又变回 siliconflow"" 通常只有三种原因：

1. **占位符 + 环境变量**：原来写的是 `base-url: ${AI_BASE_URL:https://api.siliconflow.cn}`。
   如果你在 IDE 运行配置 / 系统环境变量 / 启动脚本里设过 `AI_BASE_URL=https://api.siliconflow.cn`，
   那么改文件里的默认值完全没用——环境变量优先级更高。
   现在已改成字面量 `base-url: https://api.deepseek.com`，不再受 `AI_BASE_URL` 影响。
2. **改错了副本**：运行时的 classpath 是 `target/classes`，它由 Maven 从 `src/main/resources` 复制。
   只改 `target/classes/application.yml`，下次构建就被覆盖；只改 `src/...` 而不重新构建，运行时仍是旧值。
   正确姿势：改 `src/main/resources/` 下文件 → `mvn clean compile`（或 IDE Rebuild）→ **重启进程**。
3. **进程没重启**：配置只在启动时读取一次，保存文件不会热生效。

### 自检清单

```powershell
# 1. 看源码里的配置（应为 api.deepseek.com / deepseek-chat）
Select-String src/main/resources/application.yml,src/main/resources/application-secret.yml -Pattern 'base-url|model:|api-key'

# 2. 看运行时 classpath 里的副本（两者必须一致）
Select-String target/classes/application.yml,target/classes/application-secret.yml -Pattern 'base-url|model:|api-key'

# 3. 确认没有同名环境变量在捣乱
Get-ChildItem Env: | Where-Object Name -in 'AI_BASE_URL','AI_MODEL','DEEPSEEK_API_KEY'
```

启动日志里会打印一行 `AI 配置: base-url=..., model=...`（见 `ChatClientConfig`），
以那一行为准；如果它显示 `api.siliconflow.cn`，说明上面三步里还有一步没做到。

> 如果仍然想用硅基流动：把 `base-url` 改回 `https://api.siliconflow.cn`，
> `model` 改回 `deepseek-ai/DeepSeek-V3`，并换成硅基流动的 Key。
