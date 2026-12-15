package com.expense.controller;

import com.expense.dto.RolePermissionRequest;
import com.expense.dto.RoleSaveRequest;
import com.expense.entity.Result;
import com.expense.entity.Role;
import com.expense.security.PermissionChecker;
import com.expense.service.RoleService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 角色管理与角色权限配置（权限管理模块）。
 * 查询需要 user:view，增删改需要 user:edit。
 */
@RestController
@RequestMapping("/api/role")
public class RoleController {

    @Autowired
    private RoleService roleService;
    @Autowired
    private PermissionChecker permissionChecker;

    /** 全部角色（含停用状态，供人员列表筛选与角色权限页使用） */
    @GetMapping("/list")
    public Result<List<Role>> list() {
        permissionChecker.require("user:view");
        return Result.success(roleService.listAll());
    }

    /** 新建角色 */
    @PostMapping
    public Result<Map<String, Object>> create(@RequestBody RoleSaveRequest req) {
        permissionChecker.require("user:edit");
        Role role = roleService.create(req);
        Map<String, Object> data = new HashMap<>();
        data.put("id", role.getId());
        return Result.success(data);
    }

    /** 修改角色基础信息 */
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Integer id, @RequestBody RoleSaveRequest req) {
        permissionChecker.require("user:edit");
        roleService.update(id, req);
        return Result.success();
    }

    /** 删除角色（逻辑删除） */
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Integer id) {
        permissionChecker.require("user:edit");
        roleService.delete(id);
        return Result.success();
    }

    /** 角色当前勾选的权限 ID */
    @GetMapping("/{id}/permissions")
    public Result<List<Integer>> permissions(@PathVariable Integer id) {
        permissionChecker.require("user:view");
        return Result.success(roleService.permIds(id));
    }

    /** 修改角色权限（全量覆盖） */
    @PutMapping("/{id}/permissions")
    public Result<Void> updatePermissions(@PathVariable Integer id, @RequestBody RolePermissionRequest req) {
        permissionChecker.require("user:edit");
        roleService.updatePermissions(id, req.getPermIds());
        return Result.success();
    }
}
