package com.expense.exception;

import com.expense.entity.common.Result;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * 全局异常处理：只兜住业务层主动抛出的「无权限」与唯一键冲突，
 * 其余异常继续走 Spring Boot 默认处理（500 + 错误 JSON）。
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Log log = LogFactory.getLog(GlobalExceptionHandler.class);

    @ExceptionHandler(ForbiddenException.class)
    public ResponseEntity<Result<Void>> handleForbidden(ForbiddenException e) {
        log.warn("拒绝访问：" + e.getMessage());
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Result.error(e.getMessage()));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public Result<Void> handleDuplicate(DataIntegrityViolationException e) {
        log.warn("数据唯一约束冲突：" + e.getMostSpecificCause().getMessage());
        return Result.error("数据已存在或违反唯一约束，请检查账号、工号是否重复");
    }

    /** 业务校验失败：与接口约定一致，HTTP 200 + code=1 */
    @ExceptionHandler(IllegalArgumentException.class)
    public Result<Void> handleIllegalArgument(IllegalArgumentException e) {
        log.warn("业务校验失败：" + e.getMessage());
        return Result.error(e.getMessage());
    }
}
