package com.expense.security;

import com.expense.exception.ForbiddenException;
import com.expense.mapper.system.PermissionMapper;
import com.expense.utils.ThreadLocalUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 权限校验：从当前登录用户（LoginInterceptor 写入 ThreadLocal）的启用角色
 * 合并权限标识，判断是否具备指定权限（如 user:view / user:edit）。
 */
@Component
public class PermissionChecker {

    @Autowired
    private PermissionMapper permissionMapper;

    public boolean has(String permCode) {
        Integer userId = ThreadLocalUtil.getCurrentUserId();
        if (userId == null) {
            return false;
        }
        List<String> codes = permissionMapper.selectCodesByUserId(userId);
        return codes != null && codes.contains(permCode);
    }

    public void require(String permCode) {
        if (!has(permCode)) {
            throw new ForbiddenException("无权限执行该操作（需要权限：" + permCode + "）");
        }
    }

    /** 满足任一权限即可 */
    public void requireAny(String... permCodes) {
        for (String code : permCodes) {
            if (has(code)) {
                return;
            }
        }
        throw new ForbiddenException("无权限执行该操作（需要权限：" + String.join(" 或 ", permCodes) + "）");
    }
}
