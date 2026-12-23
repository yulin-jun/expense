package com.expense.controller.org;

import com.expense.dto.org.CompanyOption;
import com.expense.dto.org.CompanyQuery;
import com.expense.dto.org.CompanySaveRequest;
import com.expense.dto.org.CompanyVo;
import com.expense.dto.common.PageResult;
import com.expense.entity.org.Company;
import com.expense.entity.common.Result;
import com.expense.security.PermissionChecker;
import com.expense.service.org.CompanyService;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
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

/**
 * 公司维护（机构部门-公司节点）：报销按公司整体归集，查询与维护受角色数据范围约束。
 * 查询需要 company:view，增删改需要 company:edit。
 */
@RestController
@RequestMapping("/api/company")
public class CompanyController {

    private static final Log log = LogFactory.getLog(CompanyController.class);

    @Autowired
    private CompanyService companyService;
    @Autowired
    private PermissionChecker permissionChecker;

    /** 公司分页（仅返回当前用户数据权限范围内的公司） */
    @GetMapping("/page")
    public Result<PageResult<CompanyVo>> page(CompanyQuery query) {
        permissionChecker.require("company:view");
        PageResult<CompanyVo> page = companyService.page(query);
        log.info("查询公司分页：pageNum=" + query.getPageNum() + "，pageSize=" + query.getPageSize()
                + "，keyword=" + query.getKeyword() + "，status=" + query.getStatus()
                + "，返回 total=" + page.getTotal() + "，本页 " + listSize(page.getRecords()) + " 条");
        return Result.success(page);
    }

    /** 公司下拉选项（按数据权限过滤，供报销单、人员与筛选使用） */
    @GetMapping("/options")
    public Result<List<CompanyOption>> options() {
        List<CompanyOption> list = companyService.listOptions();
        log.info("查询公司下拉选项：返回 " + list.size() + " 家公司");
        return Result.success(list);
    }

    /** 公司详情 */
    @GetMapping("/{id}")
    public Result<CompanyVo> detail(@PathVariable Integer id) {
        permissionChecker.require("company:view");
        CompanyVo vo = companyService.detail(id);
        log.info("查询公司详情：id=" + id + "，companyName=" + vo.getCompanyName()
                + "，status=" + vo.getStatus());
        return Result.success(vo);
    }

    /** 新建公司 */
    @PostMapping
    public Result<Map<String, Object>> create(@RequestBody CompanySaveRequest req) {
        permissionChecker.require("company:edit");
        Company company = companyService.create(req);
        log.info("新建公司：id=" + company.getId() + "，companyName=" + company.getCompanyName());
        Map<String, Object> data = new HashMap<>();
        data.put("id", company.getId());
        return Result.success(data);
    }

    /** 修改公司 */
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Integer id, @RequestBody CompanySaveRequest req) {
        permissionChecker.require("company:edit");
        companyService.update(id, req);
        log.info("修改公司：id=" + id + "，companyName=" + req.getCompanyName() + "，status=" + req.getStatus());
        return Result.success();
    }

    /** 删除公司（逻辑删除） */
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Integer id) {
        permissionChecker.require("company:edit");
        companyService.delete(id);
        log.info("删除公司：id=" + id);
        return Result.success();
    }

    private static int listSize(List<?> list) {
        return list == null ? 0 : list.size();
    }
}
