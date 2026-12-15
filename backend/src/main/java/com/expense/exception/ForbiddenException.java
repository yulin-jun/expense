package com.expense.exception;

/** 无权限执行操作，由全局异常处理器转为 HTTP 403 + Result JSON */
public class ForbiddenException extends RuntimeException {
    public ForbiddenException(String message) {
        super(message);
    }
}
