package com.backend.controller;

import com.backend.entity.Result;
import com.backend.entity.User;
import com.backend.service.UserService;
import com.backend.utils.JwtUtil;
import com.backend.utils.MD5Util;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/user")
@Validated
public class UserController {

    @Autowired
    private UserService userService;

    // 用户注册
    @PostMapping("/register")
    public Result<Void> register(String username, String password) {
        //查询用户
        User u = userService.findByUserName(username);
        if (u == null) {
            //没有占用
            //注册
            userService.register(username, password);
            return Result.success();
        } else {
            //占用
            return Result.error("用户名已被占用");
        }
    }

    // 用户登录
    @PostMapping("/login")
    public Result<String> login(String username, String password) {
        //根据用户名查询用户
        User loginuser = userService.findByUserName(username);
        //判断用户是否存在
        if (loginuser == null) {
            return Result.error("用户名错误");
        }
        //判断密码是否正确
        if (MD5Util.getMD5String(password).equals(loginuser.getPassword())) {
            Map<String, Object> claims = new HashMap<>();
            claims.put("id", loginuser.getId());
            claims.put("username", loginuser.getUsername());
            String token = JwtUtil.genToken(claims);
            return Result.success(token);
        }
        return Result.error("密码错误");
    }
}
