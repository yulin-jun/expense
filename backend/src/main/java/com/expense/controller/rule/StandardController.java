package com.expense.controller.rule;

import com.expense.dto.common.PageResult;
import com.expense.dto.rule.StandardQuery;
import com.expense.dto.rule.StandardSaveRequest;
import com.expense.entity.common.Result;
import com.expense.entity.rule.ExpenseStandard;
import com.expense.entity.system.User;
import com.expense.mapper.system.UserMapper;
import com.expense.service.rule.StandardService;
import com.expense.utils.ThreadLocalUtil;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

/**
 * 费用标准维护与匹配：住宿、餐饮、交通等限额，按「报销类型 + 费用类型 + 职级 + 城市级别」四元组匹配。
 * 登录即可访问（权限种子未单独设置标准权限项）。
 */
@RestController
@RequestMapping("/api/standard")
public class StandardController {

    private static final Log log = LogFactory.getLog(StandardController.class);

    @Autowired
    private StandardService standardService;

    @Autowired
    private UserMapper userMapper;

    /** 费用标准分页 */
    @GetMapping("/page")
    public Result<PageResult<ExpenseStandard>> page(StandardQuery query) {
        PageResult<ExpenseStandard> page = standardService.page(query);
        log.info("查询费用标准分页：keyword=" + query.getKeyword() + "，claimType=" + query.getClaimType()
                + "，expenseType=" + query.getExpenseType() + "，cityLevel=" + query.getCityLevel()
                + "，status=" + query.getStatus() + "，返回 total=" + page.getTotal());
        return Result.success(page);
    }

    /** 匹配费用标准（无匹配时 data 为 null） */
    @GetMapping("/match")
    public Result<ExpenseStandard> match(@RequestParam Integer claimType,
                                         @RequestParam Integer expenseType,
                                         @RequestParam Integer cityLevel,
                                         @RequestParam(required = false) String jobLevel) {
        ExpenseStandard standard = standardService.match(claimType, expenseType, jobLevel, cityLevel);
        log.info("匹配费用标准：claimType=" + claimType + "，expenseType=" + expenseType
                + "，cityLevel=" + cityLevel + "，jobLevel=" + jobLevel
                + "，命中=" + (standard == null ? "无" : standard.getStandardCode()));
        return Result.success(standard);
    }

    /** 填单阶段标准提示：按城市文本推断城市级别，使用当前登录用户职级匹配 */
    @GetMapping("/hint")
    public Result<ExpenseStandard> hint(@RequestParam Integer claimType,
                                        @RequestParam Integer expenseType,
                                        @RequestParam(required = false) String city) {
        String jobLevel = null;
        Integer userId = ThreadLocalUtil.getCurrentUserId();
        if (userId != null) {
            User user = userMapper.findById(userId);
            if (user != null) {
                jobLevel = user.getJobLevel();
            }
        }
        ExpenseStandard standard = standardService.hint(claimType, expenseType, city, jobLevel);
        log.info("填单费用标准提示：claimType=" + claimType + "，expenseType=" + expenseType
                + "，city=" + city + "，jobLevel=" + jobLevel
                + "，命中=" + (standard == null ? "无" : standard.getStandardCode()));
        return Result.success(standard);
    }

    /** 费用标准详情 */
    @GetMapping("/{id}")
    public Result<ExpenseStandard> detail(@PathVariable Integer id) {
        ExpenseStandard standard = standardService.detail(id);
        log.info("查询费用标准详情：id=" + id + "，code=" + standard.getStandardCode());
        return Result.success(standard);
    }

    /** 新建费用标准 */
    @PostMapping
    public Result<Map<String, Object>> create(@RequestBody StandardSaveRequest req) {
        ExpenseStandard standard = standardService.create(req);
        log.info("新建费用标准：id=" + standard.getId() + "，code=" + standard.getStandardCode()
                + "，name=" + standard.getStandardName());
        Map<String, Object> data = new HashMap<>();
        data.put("id", standard.getId());
        return Result.success(data);
    }

    /** 修改费用标准 */
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Integer id, @RequestBody StandardSaveRequest req) {
        standardService.update(id, req);
        log.info("修改费用标准：id=" + id + "，code=" + req.getStandardCode() + "，name=" + req.getStandardName());
        return Result.success();
    }

    /** 删除费用标准（逻辑删除） */
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Integer id) {
        standardService.delete(id);
        log.info("删除费用标准：id=" + id);
        return Result.success();
    }
}
