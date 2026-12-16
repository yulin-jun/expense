package com.expense.controller;

import com.expense.dto.DeptOption;
import com.expense.dto.DeptSaveRequest;
import com.expense.dto.DeptVo;
import com.expense.dto.OrgNode;
import com.expense.entity.Department;
import com.expense.entity.Result;
import com.expense.mapper.DepartmentMapper;
import com.expense.security.PermissionChecker;
import com.expense.service.DeptService;
import com.expense.service.OrgService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 部门下拉、组织树与部门维护。
 * 查询需要 company:view，增删改需要 company:edit；数据范围按当前用户角色裁剪。
 */
@RestController
@RequestMapping("/api/dept")
public class DeptController {

    @Autowired
    private DepartmentMapper departmentMapper;
    @Autowired
    private OrgService orgService;
    @Autowired
    private DeptService deptService;
    @Autowired
    private PermissionChecker permissionChecker;

    @GetMapping("/options")
    public Result<List<DeptOption>> options(@RequestParam(value = "companyId", required = false) Integer companyId) {
        return Result.success(departmentMapper.listOptions(companyId));
    }

    /**
     * 左侧组织树：公司 → 部门（多级），管理员可见全部，其余按角色数据范围
     * @param includeDisabled 机构管理页传 true 以展示停用机构，其他场景默认仅启用
     * @param scope 组织树口径：dept（默认，部门范围仅展示授权部门及下级）；company（机构部门页）
     *              表示按公司整体展示，只要用户对该公司有权限，即展示并维护该公司完整机构层级
     */
    @GetMapping("/tree")
    public Result<List<OrgNode>> tree(
            @RequestParam(value = "includeDisabled", defaultValue = "false") boolean includeDisabled,
            @RequestParam(value = "scope", defaultValue = "dept") String scope) {
        return Result.success(orgService.tree(includeDisabled, "company".equalsIgnoreCase(scope)));
    }

    /** 部门详情 */
    @GetMapping("/{id}")
    public Result<DeptVo> detail(@PathVariable Integer id) {
        permissionChecker.require("company:view");
        return Result.success(deptService.detail(id));
    }

    /** 新建部门 */
    @PostMapping
    public Result<Map<String, Object>> create(@RequestBody DeptSaveRequest req) {
        permissionChecker.require("company:edit");
        Department dept = deptService.create(req);
        Map<String, Object> data = new HashMap<>();
        data.put("id", dept.getId());
        return Result.success(data);
    }

    /** 修改部门 */
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Integer id, @RequestBody DeptSaveRequest req) {
        permissionChecker.require("company:edit");
        deptService.update(id, req);
        return Result.success();
    }

    /** 删除部门（逻辑删除，仍有下级部门或人员时拒绝） */
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Integer id) {
        permissionChecker.require("company:edit");
        deptService.delete(id);
        return Result.success();
    }
}
