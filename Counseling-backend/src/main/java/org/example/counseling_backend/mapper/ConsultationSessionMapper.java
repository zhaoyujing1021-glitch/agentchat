package org.example.counseling_backend.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.example.counseling_backend.entity.ConsultationSession;

@Mapper
public interface ConsultationSessionMapper extends BaseMapper<ConsultationSession> {
}
