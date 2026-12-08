package org.example.counseling_backend.AiService;

import java.util.ArrayList;
import java.util.List;

import org.example.counseling_backend.DTO.response.ConsultationMessageResponseDTO;
import org.example.counseling_backend.DTO.response.EmotionAnalysisDTO;
import org.example.counseling_backend.entity.EmotionDiary;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.stereotype.Service;

import cn.hutool.core.util.NumberUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import lombok.extern.slf4j.Slf4j;

/**
 * AI 情绪结构化分析。
 * <p>
 * 通过 Spring AI 的 ChatClient 调用大模型，要求其只输出纯 JSON，
 * 再把结果解析成 {@link EmotionAnalysisDTO}；解析失败或模型异常时回退到本地启发式规则，
 * 保证前端永远能拿到一份完整、字段齐全的分析结果。
 * </p>
 * <p>
 * 说明：这里不使用 {@code response_format: json_object}——DeepSeek 对部分站点的该参数支持不一致，
 * 采用「Prompt 强约束 + 代码块剥离 + 首尾大括号截取」的容错方式兼容性更好。
 * </p>
 */
@Slf4j
@Service
public class EmotionAnalysisService {

  /** 系统提示：只输出 JSON */
  private static final String SYSTEM_PROMPT = """
      你是一名专业、温和的心理测评助手。
      你的唯一任务是输出一个 JSON 对象，绝对不能输出解释性文字、Markdown、代码块或任何多余内容。
      所有字符串使用简体中文，improvementSuggestions 与 keywords 必须是字符串数组。
      """;

  private final ChatClient chatClient;

  public EmotionAnalysisService(OpenAiChatModel chatModel) {
    this.chatClient = ChatClient.builder(chatModel)
        .defaultSystem(SYSTEM_PROMPT)
        .build();
  }

  // ------------------------------------------------------------------
  // 对外方法
  // ------------------------------------------------------------------

  /**
   * 分析一条情绪日记。
   */
  public EmotionAnalysisDTO analyzeDiary(EmotionDiary diary) {
    if (diary == null) {
      return fallbackDiary(null);
    }
    String prompt = buildDiaryPrompt(diary);
    EmotionAnalysisDTO parsed = requestAnalysis(prompt);
    return parsed != null ? parsed : fallbackDiary(diary);
  }

  /**
   * 分析一段咨询对话（取最近若干条消息）。
   */
  public EmotionAnalysisDTO analyzeConversation(List<ConsultationMessageResponseDTO> messages) {
    if (messages == null || messages.isEmpty()) {
      return fallbackConversation();
    }
    String prompt = buildConversationPrompt(messages);
    EmotionAnalysisDTO parsed = requestAnalysis(prompt);
    return parsed != null ? parsed : fallbackConversation();
  }

  // ------------------------------------------------------------------
  // 提示词
  // ------------------------------------------------------------------

  private String buildDiaryPrompt(EmotionDiary diary) {
    return """
        请根据下面这条情绪日记，生成一份结构化情绪分析。

        【日记数据】
        情绪评分（1-10，越大越好）：%s
        主要情绪：%s
        情绪触发因素：%s
        日记正文：%s
        睡眠质量（1-5，越大越好）：%s
        压力水平（1-5，越大越有压力）：%s

        【输出要求】
        只输出一个 JSON 对象，不要 Markdown 代码块，不要任何额外说明，键名必须与下面完全一致：
        {
          "primaryEmotion": "主要情绪，2-4个汉字",
          "emotionScore": 0到100的整数，数值越大表示情绪越积极（不是情绪强度），
          "isNegative": true或false,
          "riskLevel": 0到3的整数（0正常 1需关注 2预警 3危机），
          "suggestion": "一句温和、具体、可执行的专业建议",
          "riskDescription": "对风险等级的一句话说明",
          "improvementSuggestions": ["改善建议1", "改善建议2", "改善建议3"],
          "keywords": ["关键词1", "关键词2"],
          "label": "情绪标签，2-4个汉字",
          "icon": "一个最贴合的情绪 emoji"
        }
        """
        .formatted(
            diary.getMoodScore() == null ? "未填写" : diary.getMoodScore(),
            StrUtil.blankToDefault(diary.getDominantEmotion(), "未填写"),
            StrUtil.blankToDefault(diary.getEmotionTriggers(), "无"),
            StrUtil.blankToDefault(diary.getDiaryContent(), "无"),
            diary.getSleepQuality() == null ? "未填写" : diary.getSleepQuality(),
            diary.getStressLevel() == null ? "未填写" : diary.getStressLevel());
  }

  private String buildConversationPrompt(List<ConsultationMessageResponseDTO> messages) {
    int from = Math.max(0, messages.size() - 10);
    StringBuilder transcript = new StringBuilder();
    for (int i = from; i < messages.size(); i++) {
      ConsultationMessageResponseDTO message = messages.get(i);
      String role = message.getSenderType() != null && message.getSenderType() == 1 ? "用户" : "AI助手";
      transcript.append(role).append("：")
          .append(StrUtil.maxLength(StrUtil.blankToDefault(message.getContent(), ""), 300))
          .append('\n');
    }

    return """
        下面是一段心理咨询对话记录（按时间排序），请分析「用户」当前的情绪状态。

        【对话记录】
        %s

        【输出要求】
        只输出一个 JSON 对象，不要 Markdown 代码块，不要任何额外说明，键名必须与下面完全一致：
        {
          "primaryEmotion": "用户当前主要情绪，2-4个汉字",
          "emotionScore": 0到100的整数，数值越大表示情绪越积极,
          "isNegative": true或false,
          "riskLevel": 0到3的整数（0正常 1需关注 2预警 3危机）,
          "suggestion": "一句温和、具体、可执行的建议",
          "riskDescription": "对风险等级的一句话说明",
          "improvementSuggestions": ["可执行的小行动1", "可执行的小行动2", "可执行的小行动3"],
          "keywords": ["关键词1", "关键词2"],
          "label": "情绪标签，2-4个汉字",
          "icon": "一个最贴合的情绪 emoji"
        }
        若出现自伤、自杀等高风险表述，请把 riskLevel 设为 3，并在 riskDescription 中明确建议立即寻求专业帮助。
        """
        .formatted(transcript);
  }

  // ------------------------------------------------------------------
  // 调用与解析
  // ------------------------------------------------------------------

  /**
   * 调用大模型并解析；任何异常都返回 null，由调用方走兜底逻辑。
   */
  private EmotionAnalysisDTO requestAnalysis(String prompt) {
    try {
      String raw = chatClient.prompt().user(prompt).call().content();
      if (StrUtil.isBlank(raw)) {
        log.warn("AI 情绪分析返回为空");
        return null;
      }
      return parse(raw);
    } catch (Exception e) {
      log.warn("AI 情绪分析调用失败，将使用本地兜底结果: {}", e.getMessage());
      return null;
    }
  }

  /**
   * 容错解析：剥离 Markdown 代码块 → 截取首尾大括号 → 按字段宽松读取 → 归一化。
   */
  private EmotionAnalysisDTO parse(String raw) {
    String json = stripMarkdown(raw);
    int start = json.indexOf('{');
    int end = json.lastIndexOf('}');
    if (start < 0 || end <= start) {
      log.warn("AI 情绪分析返回内容不是 JSON: {}", StrUtil.maxLength(raw, 200));
      return null;
    }
    json = json.substring(start, end + 1);

    try {
      JSONObject obj = JSONUtil.parseObj(json);
      EmotionAnalysisDTO dto = EmotionAnalysisDTO.builder()
          .primaryEmotion(firstNonBlank(obj, "primaryEmotion", "primary_emotion", "emotion"))
          .emotionScore(firstInt(obj, "emotionScore", "emotion_score", "score"))
          .isNegative(firstBool(obj, "isNegative", "is_negative", "negative"))
          .riskLevel(firstInt(obj, "riskLevel", "risk_level"))
          .suggestion(firstNonBlank(obj, "suggestion", "advice"))
          .riskDescription(firstNonBlank(obj, "riskDescription", "risk_description"))
          .improvementSuggestions(stringList(obj, "improvementSuggestions", "improvement_suggestions"))
          .keywords(stringList(obj, "keywords"))
          .label(firstNonBlank(obj, "label"))
          .icon(firstNonBlank(obj, "icon", "emoji"))
          .build();
      return normalize(dto);
    } catch (Exception e) {
      log.warn("AI 情绪分析 JSON 解析失败: {} | 原文: {}", e.getMessage(), StrUtil.maxLength(raw, 200));
      return null;
    }
  }

  private String stripMarkdown(String raw) {
    String text = raw.trim();
    if (!text.startsWith("```")) {
      return text;
    }
    // 去掉 ```json / ``` 开头那一行
    int firstLineEnd = text.indexOf('\n');
    if (firstLineEnd > 0) {
      text = text.substring(firstLineEnd + 1);
    }
    int fenceEnd = text.lastIndexOf("```");
    if (fenceEnd >= 0) {
      text = text.substring(0, fenceEnd);
    }
    return text.trim();
  }

  // ------------------------------------------------------------------
  // 字段宽松读取
  // ------------------------------------------------------------------

  private String firstNonBlank(JSONObject obj, String... keys) {
    for (String key : keys) {
      String value = obj.getStr(key);
      if (StrUtil.isNotBlank(value)) {
        return value.trim();
      }
    }
    return null;
  }

  private Integer firstInt(JSONObject obj, String... keys) {
    for (String key : keys) {
      Object value = obj.get(key);
      if (value instanceof Number number) {
        return number.intValue();
      }
      if (value instanceof String str && StrUtil.isNotBlank(str) && NumberUtil.isNumber(str.trim())) {
        try {
          return (int) Double.parseDouble(str.trim());
        } catch (NumberFormatException ignored) {
          // 继续尝试下一个 key
        }
      }
    }
    return null;
  }

  private Boolean firstBool(JSONObject obj, String... keys) {
    for (String key : keys) {
      Object value = obj.get(key);
      if (value instanceof Boolean bool) {
        return bool;
      }
      if (value instanceof String str) {
        String normalized = str.trim().toLowerCase();
        if ("true".equals(normalized) || "是".equals(normalized)) {
          return true;
        }
        if ("false".equals(normalized) || "否".equals(normalized)) {
          return false;
        }
      }
    }
    return null;
  }

  private List<String> stringList(JSONObject obj, String... keys) {
    List<String> result = new ArrayList<>();
    for (String key : keys) {
      Object value = obj.get(key);
      if (value instanceof JSONArray array) {
        for (Object item : array) {
          if (item != null && StrUtil.isNotBlank(item.toString())) {
            result.add(item.toString().trim());
          }
        }
        if (!result.isEmpty()) {
          return result;
        }
      } else if (value instanceof String str && StrUtil.isNotBlank(str)) {
        // 模型偶尔会返回逗号分隔的字符串
        for (String part : str.split("[,，;；]")) {
          if (StrUtil.isNotBlank(part)) {
            result.add(part.trim());
          }
        }
        if (!result.isEmpty()) {
          return result;
        }
      }
    }
    return result;
  }

  // ------------------------------------------------------------------
  // 归一化与兜底
  // ------------------------------------------------------------------

  /**
   * 补齐缺失字段并纠偏取值范围，确保前端不会出现 undefined / 越界百分比。
   */
  private EmotionAnalysisDTO normalize(EmotionAnalysisDTO dto) {
    EmotionAnalysisDTO fallback = fallbackConversation();

    String emotion = StrUtil.blankToDefault(dto.getPrimaryEmotion(), fallback.getPrimaryEmotion());
    int score = dto.getEmotionScore() == null ? fallback.getEmotionScore() : dto.getEmotionScore();
    score = Math.max(0, Math.min(100, score));
    int risk = dto.getRiskLevel() == null ? fallback.getRiskLevel() : dto.getRiskLevel();
    risk = Math.max(0, Math.min(3, risk));
    Boolean negative = dto.getIsNegative();
    if (negative == null) {
      negative = score < 50;
    }

    return EmotionAnalysisDTO.builder()
        .primaryEmotion(emotion)
        .emotionScore(score)
        .isNegative(negative)
        .riskLevel(risk)
        .suggestion(StrUtil.blankToDefault(dto.getSuggestion(), fallback.getSuggestion()))
        .riskDescription(StrUtil.blankToDefault(dto.getRiskDescription(), fallback.getRiskDescription()))
        .improvementSuggestions(dto.getImprovementSuggestions() == null
            || dto.getImprovementSuggestions().isEmpty()
                ? fallback.getImprovementSuggestions()
                : dto.getImprovementSuggestions())
        .keywords(dto.getKeywords() == null ? new ArrayList<>() : dto.getKeywords())
        .label(StrUtil.blankToDefault(dto.getLabel(), emotion))
        .icon(StrUtil.blankToDefault(dto.getIcon(), "🙂"))
        .build();
  }

  /**
   * 日记分析的本地兜底：直接用用户自评的 moodScore 推导，保证有数据可展示。
   */
  private EmotionAnalysisDTO fallbackDiary(EmotionDiary diary) {
    int mood = diary == null || diary.getMoodScore() == null ? 5 : diary.getMoodScore();
    int score = Math.max(0, Math.min(100, mood * 10));
    boolean negative = mood <= 4;
    int risk = mood <= 2 ? 2 : (mood <= 4 ? 1 : 0);

    String emotion;
    if (mood >= 8) {
      emotion = "愉快";
    } else if (mood >= 6) {
      emotion = "平静";
    } else if (mood >= 4) {
      emotion = "低落";
    } else {
      emotion = "焦虑";
    }

    return EmotionAnalysisDTO.builder()
        .primaryEmotion(emotion)
        .emotionScore(score)
        .isNegative(negative)
        .riskLevel(risk)
        .suggestion("记录情绪本身就是很好的自我关照，试着给自己一点喘息的空间。")
        .riskDescription(negative ? "情绪偏低，建议多关注自己的状态" : "情绪状态平稳")
        .improvementSuggestions(List.of("规律作息", "适度运动", "和信任的人聊聊"))
        .keywords(List.of(emotion))
        .label(emotion)
        .icon(negative ? "😔" : "🙂")
        .build();
  }

  /**
   * 对话分析的本地兜底：保守返回中性。
   */
  private EmotionAnalysisDTO fallbackConversation() {
    return EmotionAnalysisDTO.builder()
        .primaryEmotion("中性")
        .emotionScore(50)
        .isNegative(false)
        .riskLevel(0)
        .suggestion("情绪状态平稳，慢慢来就好")
        .riskDescription("当前情绪状态稳定，无需特别关注")
        .improvementSuggestions(List.of("保持规律作息", "适当运动", "与朋友交流"))
        .keywords(new ArrayList<>())
        .label("中性")
        .icon("😐")
        .build();
  }
}
