package org.example.counseling_backend.controller;

import org.example.counseling_backend.DTO.command.EmotionDiaryCommandDTO;
import org.example.counseling_backend.DTO.response.EmotionDiaryResponseDTO;
import org.example.counseling_backend.common.Result;
import org.example.counseling_backend.common.service.EmotionDiaryService;
import org.example.counseling_backend.entity.EmotionDiary;
import org.example.counseling_backend.exception.BusinessException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.baomidou.mybatisplus.core.metadata.IPage;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/emotion-diary")
public class EmotionDiaryController {

  @Autowired
  private EmotionDiaryService emotionDiaryService;

  /**
   * 提交情绪日记。
   * <p>
   * userId 一律取自登录态；同一用户同一天重复提交会覆盖原记录（避免唯一索引冲突）。
   * </p>
   */
  @PostMapping
  public Result<EmotionDiary> saveDiary(
      @Valid @RequestBody EmotionDiaryCommandDTO commandDTO,
      Authentication authentication) {
    return Result.ok(emotionDiaryService.saveOrUpdate(requireUserId(authentication), commandDTO));
  }

  /**
   * 管理端分页查询情绪日记。
   *
   * @param userId    可选，按用户筛选
   * @param moodScore 可选，情绪评分区间，如 "1-3" / "4-6" / "7-10"
   */
  @GetMapping("/admin/page")
  public Result<IPage<EmotionDiaryResponseDTO>> pageDiaries(
      @RequestParam(defaultValue = "1") long current,
      @RequestParam(defaultValue = "10") long size,
      @RequestParam(required = false) Long userId,
      @RequestParam(required = false) String moodScore,
      Authentication authentication) {
    return Result.ok(emotionDiaryService.pageDiaries(
        requireUserId(authentication), current, size, userId, moodScore));
  }

  /**
   * 管理端删除指定情绪日记。
   */
  @DeleteMapping("/admin/{id}")
  public Result<Void> deleteDiary(
      @PathVariable Long id,
      Authentication authentication) {
    emotionDiaryService.deleteDiary(requireUserId(authentication), id);
    return Result.ok();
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
