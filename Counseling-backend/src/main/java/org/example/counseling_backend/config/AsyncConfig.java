package org.example.counseling_backend.config;

import java.util.concurrent.Executor;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/**
 * 异步任务配置。
 * <p>
 * 情绪日记提交后需要异步调用大模型做分析，避免阻塞用户请求；
 * 这里显式提供一个有界线程池，防止高并发下无限创建线程。
 * </p>
 */
@Configuration
@EnableAsync
public class AsyncConfig {

  @Bean("emotionAnalysisExecutor")
  public Executor emotionAnalysisExecutor() {
    ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
    executor.setCorePoolSize(2);
    executor.setMaxPoolSize(4);
    executor.setQueueCapacity(50);
    executor.setKeepAliveSeconds(60);
    executor.setThreadNamePrefix("emotion-analysis-");
    executor.setWaitForTasksToCompleteOnShutdown(true);
    executor.setAwaitTerminationSeconds(10);
    executor.initialize();
    return executor;
  }
}
