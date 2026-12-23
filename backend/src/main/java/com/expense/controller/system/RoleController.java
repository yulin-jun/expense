package com.expense.controller.system;

import com.expense.dto.system.RolePermissionRequest;
import com.expense.dto.system.RoleSaveRequest;
import com.expense.entity.common.Result;
import com.expense.entity.system.Role;
import com.expense.security.PermissionChecker;
import com.expense.service.system.RoleService;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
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

    private static final Log log = LogFactory.getLog(RoleController.class);

    @Autowired
    private RoleService roleService;
    @Autowired
    private PermissionChecker permissionChecker;

    /** 全部角色（含停用状态，供人员列表筛选与角色权限页使用） */
    @GetMapping("/list")
    public Result<List<Role>> list() {
        permissionChecker.require("user:view");
        List<Role> roles = roleService.listAll();
        log.info("查询角色列表：返回 " + roles.size() + " 个角色");
        return Result.success(roles);
    }

    /** 新建角色 */
    @PostMapping
    public Result<Map<String, Object>> create(@RequestBody RoleSaveRequest req) {
        permissionChecker.require("user:edit");
        Role role = roleService.create(req);
        log.info("新建角色：id=" + role.getId() + "，roleName=" + role.getRoleName()
                + "，dataScope=" + role.getDataScope());
        Map<String, Object> data = new HashMap<>();
        data.put("id", role.getId());
        return Result.success(data);
    }

    /** 修改角色基础信息 */
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Integer id, @RequestBody RoleSaveRequest req) {
        permissionChecker.require("user:edit");
        roleService.update(id, req);
        log.info("修改角色：id=" + id + "，roleName=" + req.getRoleName()
                + "，dataScope=" + req.getDataScope() + "，status=" + req.getStatus());
        return Result.success();
    }

    /** 删除角色（逻辑删除） */
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Integer id) {
        permissionChecker.require("user:edit");
        roleService.delete(id);
        log.info("删除角色：id=" + id);
        return Result.success();
    }

    /** 角色当前勾选的权限 ID */
    @GetMapping("/{id}/permissions")
    public Result<List<Integer>> permissions(@PathVariable Integer id) {
        permissionChecker.require("user:view");
        List<Integer> permIds = roleService.permIds(id);
        log.info("查询角色权限：roleId=" + id + "，已授权 " + (permIds == null ? 0 : permIds.size()) + " 项");
        return Result.success(permIds);
    }

    /** 修改角色权限（全量覆盖） */
    @PutMapping("/{id}/permissions")
    public Result<Void> updatePermissions(@PathVariable Integer id, @RequestBody RolePermissionRequest req) {
        permissionChecker.require("user:edit");
        roleService.updatePermissions(id, req.getPermIds());
        log.info("修改角色权限：roleId=" + id + "，授权 " + (req.getPermIds() == null ? 0 : req.getPermIds().size()) + " 项");
        return Result.success();
    }
}
