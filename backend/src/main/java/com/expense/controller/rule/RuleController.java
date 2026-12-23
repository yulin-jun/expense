package com.expense.controller.rule;

import com.expense.dto.common.PageResult;
import com.expense.dto.rule.RuleLogQuery;
import com.expense.dto.rule.RuleLogVo;
import com.expense.dto.rule.RuleQuery;
import com.expense.dto.rule.RuleSaveRequest;
import com.expense.dto.rule.RuleVo;
import com.expense.dto.system.StatusRequest;
import com.expense.entity.common.Result;
import com.expense.entity.rule.Rule;
import com.expense.security.PermissionChecker;
import com.expense.service.rule.RuleService;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

/**
 * 规则引擎：审核规则维护与执行日志查询。
 * 查询需要 rule:view，新增/修改/启停需要 rule:edit。
 */
@RestController
@RequestMapping("/api/rule")
public class RuleController {

    private static final Log log = LogFactory.getLog(RuleController.class);

    @Autowired
    private RuleService ruleService;
    @Autowired
    private PermissionChecker permissionChecker;

    /** 规则分页 */
    @GetMapping("/page")
    public Result<PageResult<Rule>> page(RuleQuery query) {
        permissionChecker.require("rule:view");
        PageResult<Rule> page = ruleService.page(query);
        log.info("查询规则分页：ruleCode=" + query.getRuleCode() + "，ruleName=" + query.getRuleName()
                + "，category=" + query.getRuleCategory() + "，status=" + query.getStatus()
                + "，返回 total=" + page.getTotal());
        return Result.success(page);
    }

    /** 规则执行日志分页 */
    @GetMapping("/log/page")
    public Result<PageResult<RuleLogVo>> pageLogs(RuleLogQuery query) {
        permissionChecker.require("rule:view");
        PageResult<RuleLogVo> page = ruleService.pageLogs(query);
        log.info("查询规则执行日志：keyword=" + query.getKeyword() + "，hitFlag=" + query.getHitFlag()
                + "，action=" + query.getAction() + "，返回 total=" + page.getTotal());
        return Result.success(page);
    }

    /** 规则详情（含可视化条件） */
    @GetMapping("/{id}")
    public Result<RuleVo> detail(@PathVariable Integer id) {
        permissionChecker.require("rule:view");
        RuleVo vo = ruleService.detail(id);
        log.info("查询规则详情：id=" + id + "，code=" + vo.getRuleCode()
                + "，conditions=" + (vo.getConditions() == null ? 0 : vo.getConditions().size()));
        return Result.success(vo);
    }

    /** 新建规则 */
    @PostMapping
    public Result<Map<String, Object>> create(@RequestBody RuleSaveRequest req) {
        permissionChecker.require("rule:edit");
        Rule rule = ruleService.create(req);
        log.info("新建规则：id=" + rule.getId() + "，code=" + rule.getRuleCode() + "，name=" + rule.getRuleName());
        Map<String, Object> data = new HashMap<>();
        data.put("id", rule.getId());
        return Result.success(data);
    }

    /** 修改规则（版本号自增，条件明细全量覆盖） */
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Integer id, @RequestBody RuleSaveRequest req) {
        permissionChecker.require("rule:edit");
        ruleService.update(id, req);
        log.info("修改规则：id=" + id + "，code=" + req.getRuleCode() + "，name=" + req.getRuleName());
        return Result.success();
    }

    /** 启用 / 停用规则 */
    @PutMapping("/{id}/status")
    public Result<Void> updateStatus(@PathVariable Integer id, @RequestBody StatusRequest req) {
        permissionChecker.require("rule:edit");
        ruleService.updateStatus(id, req == null ? null : req.getStatus());
        log.info("更新规则状态：id=" + id + "，status=" + (req == null ? null : req.getStatus()));
        return Result.success();
    }
}
