package com.expense.controller.system;

import com.expense.entity.system.Permission;
import com.expense.entity.common.Result;
import com.expense.mapper.system.PermissionMapper;
import com.expense.security.PermissionChecker;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 权限清单：角色权限配置页左侧勾选的数据源 */
@RestController
@RequestMapping("/api/permission")
public class PermissionController {

    private static final Log log = LogFactory.getLog(PermissionController.class);

    @Autowired
    private PermissionMapper permissionMapper;
    @Autowired
    private PermissionChecker permissionChecker;

    @GetMapping("/list")
    public Result<List<Permission>> list() {
        permissionChecker.require("user:view");
        List<Permission> list = permissionMapper.listAll();
        log.info("查询权限清单：返回 " + list.size() + " 项");
        return Result.success(list);
    }
}
