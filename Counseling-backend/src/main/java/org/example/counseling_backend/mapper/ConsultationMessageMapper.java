package org.example.counseling_backend.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.example.counseling_backend.entity.ConsultationMessage;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;

@Mapper
public interface ConsultationMessageMapper extends BaseMapper<ConsultationMessage> {
}
