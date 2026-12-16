package com.expense.controller;

import com.expense.dto.CompanyOption;
import com.expense.dto.CompanyQuery;
import com.expense.dto.CompanySaveRequest;
import com.expense.dto.CompanyVo;
import com.expense.dto.PageResult;
import com.expense.entity.Company;
import com.expense.entity.Result;
import com.expense.security.PermissionChecker;
import com.expense.service.CompanyService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 公司维护（机构部门-公司节点）：报销按公司整体归集，查询与维护受角色数据范围约束。
 * 查询需要 company:view，增删改需要 company:edit。
 */
@RestController
@RequestMapping("/api/company")
public class CompanyController {

    @Autowired
    private CompanyService companyService;
    @Autowired
    private PermissionChecker permissionChecker;

    /** 公司分页（仅返回当前用户数据权限范围内的公司） */
    @GetMapping("/page")
    public Result<PageResult<CompanyVo>> page(CompanyQuery query) {
        permissionChecker.require("company:view");
        return Result.success(companyService.page(query));
    }

    /** 公司下拉选项（按数据权限过滤，供报销单、人员与筛选使用） */
    @GetMapping("/options")
    public Result<List<CompanyOption>> options() {
        return Result.success(companyService.listOptions());
    }

    /** 公司详情 */
    @GetMapping("/{id}")
    public Result<CompanyVo> detail(@PathVariable Integer id) {
        permissionChecker.require("company:view");
        return Result.success(companyService.detail(id));
    }

    /** 新建公司 */
    @PostMapping
    public Result<Map<String, Object>> create(@RequestBody CompanySaveRequest req) {
        permissionChecker.require("company:edit");
        Company company = companyService.create(req);
        Map<String, Object> data = new HashMap<>();
        data.put("id", company.getId());
        return Result.success(data);
    }

    /** 修改公司 */
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Integer id, @RequestBody CompanySaveRequest req) {
        permissionChecker.require("company:edit");
        companyService.update(id, req);
        return Result.success();
    }

    /** 删除公司（逻辑删除） */
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Integer id) {
        permissionChecker.require("company:edit");
        companyService.delete(id);
        return Result.success();
    }
}
