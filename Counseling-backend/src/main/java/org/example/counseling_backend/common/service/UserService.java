package org.example.counseling_backend.common.service;

import org.example.counseling_backend.DTO.command.UserLoginCommandDTO;
import org.example.counseling_backend.DTO.response.UserLoginResponseDTO;
import org.example.counseling_backend.common.Result;
import org.springframework.stereotype.Service;
import org.springframework.stereotype.Service;
jakarta.annotation:jakarta.annotation-api

@Service
public class UserService {
    @Resource
    private UserMapper userMapper;

    public Result<UserLoginResponseDTO> login(UserLoginCommandDTO commandDTO) {
        LambdaQueryWrapper<User> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(User::getUsername, commandDTO.getUsername())
                .or()
                .eq(User::getEmail, commandDTO.getUsername());
        User user = userMapper.selectOne(queryWrapper);
        System.out.println(user);
        return null;
    }
}
