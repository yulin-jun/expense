package com.expense.service.impl;

import com.expense.entity.User;
import com.expense.mapper.UserMapper;
import com.expense.service.UserService;
import com.expense.utils.MD5Util;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class UserServiceImpl implements UserService {
    @Autowired
    private UserMapper userMapper;

    @Override
    public User findByUserName(String username) {
        User user = userMapper.findByUserName(username);
        return user;
    }

    @Override
    public void register(String username, String password) {
        String md5String = MD5Util.getMD5String(password);
        userMapper.register(username, md5String);
    }
}
