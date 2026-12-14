package com.service;

import com.entity.User;


public interface UserService {
    User findByUserName(String username);

    void register(String username, String password);
}
