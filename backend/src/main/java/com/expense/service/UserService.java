package com.expense.service;

import com.expense.entity.User;


public interface UserService {
    User findByUserName(String username);

    void register(String username, String password);
}
