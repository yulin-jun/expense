package com.expense.controller.common;

import com.expense.dict.common.DictOption;
import com.expense.dict.common.DictRegistry;
import com.expense.entity.common.Result;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 字典接口：字典不落库，全部由枚举导出，前端下拉框一次拉全量即可。
 * <p>数据量很小（7 个模块、30 个字典、共 121 项），建议前端启动时拉取一次并本地缓存，
 * 后续不必每次渲染都请求。</p>
 */
@RestController
@RequestMapping("/api/dict")
public class DictController {

    private static final Log log = LogFactory.getLog(DictController.class);

    /** 全部字典：{ "ClaimStatus": [{"code":0,"label":"草稿"}, ...], ... } */
    @GetMapping("/all")
    public Result<Map<String, List<DictOption>>> all() {
        Map<String, List<DictOption>> dicts = DictRegistry.all();
        int itemCount = dicts.values().stream().mapToInt(list -> list == null ? 0 : list.size()).sum();
        log.info("查询全部字典：返回 " + dicts.size() + " 组，共 " + itemCount + " 项");
        return Result.success(dicts);
    }

    /** 单个字典，如 /dict/ClaimStatus */
    @GetMapping("/{name}")
    public Result<List<DictOption>> one(@PathVariable("name") String name) {
        List<DictOption> items = DictRegistry.list(name);
        if (items == null) {
            log.warn("查询字典失败：字典不存在，name=" + name);
            return Result.error("字典不存在：" + name);
        }
        log.info("查询字典：" + name + "，返回 " + items.size() + " 项");
        return Result.success(items);
    }
}
