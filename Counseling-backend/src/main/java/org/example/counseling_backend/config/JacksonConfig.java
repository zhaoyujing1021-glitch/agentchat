package org.example.counseling_backend.config;

import java.time.format.DateTimeFormatter;

import org.springframework.boot.autoconfigure.jackson.Jackson2ObjectMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.fasterxml.jackson.datatype.jsr310.deser.LocalDateDeserializer;
import com.fasterxml.jackson.datatype.jsr310.deser.LocalDateTimeDeserializer;
import com.fasterxml.jackson.datatype.jsr310.ser.LocalDateSerializer;
import com.fasterxml.jackson.datatype.jsr310.ser.LocalDateTimeSerializer;

/**
 * 统一 Java 8 时间类型的 JSON 序列化格式。
 * <p>
 * 默认 {@code LocalDateTime} 会序列化成 {@code 2026-12-08T14:00:00}（带 T），
 * 前端直接展示会很难看，这里统一输出 {@code yyyy-MM-dd HH:mm:ss}。
 * </p>
 */
@Configuration
public class JacksonConfig {

  private static final DateTimeFormatter DATE_TIME_FORMATTER =
      DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

  private static final DateTimeFormatter DATE_FORMATTER =
      DateTimeFormatter.ofPattern("yyyy-MM-dd");

  @Bean
  public Jackson2ObjectMapperBuilderCustomizer jacksonLocalDateTimeCustomizer() {
    return builder -> builder
        .serializers(
            new LocalDateTimeSerializer(DATE_TIME_FORMATTER),
            new LocalDateSerializer(DATE_FORMATTER))
        .deserializers(
            new LocalDateTimeDeserializer(DATE_TIME_FORMATTER),
            new LocalDateDeserializer(DATE_FORMATTER));
  }
}
