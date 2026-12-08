package org.example.counseling_backend.controller;

import java.util.Map;

import org.example.counseling_backend.common.Result;
import org.example.counseling_backend.common.service.AnalyticsService;
import org.example.counseling_backend.exception.BusinessException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/data-analytics")
public class AnalyticsController {

  @Autowired
  private AnalyticsService analyticsService;

  /**
   * 后台数据看板总览：统计卡片 + 三张 ECharts 图表的原始数据。
   */
  @GetMapping("/overview")
  public Result<Map<String, Object>> overview(Authentication authentication) {
    return Result.ok(analyticsService.overview(requireUserId(authentication)));
  }

  private Long requireUserId(Authentication authentication) {
    Long userId = authentication != null && authentication.getPrincipal() instanceof Long
        ? (Long) authentication.getPrincipal()
        : null;
    if (userId == null) {
      throw new BusinessException("未获取到当前登录用户，请重新登录");
    }
    return userId;
  }
}
