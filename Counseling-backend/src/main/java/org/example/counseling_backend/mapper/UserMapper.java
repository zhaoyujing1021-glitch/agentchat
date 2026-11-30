package org.example.counseling_backend.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.example.counseling_backend.entity.User;

@Mapper
public interface UserMapper extends BaseMapper<User>{

}
