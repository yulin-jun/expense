package com.expense.security;

import lombok.Data;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * 当前登录用户的数据权限过滤条件（由 {@link DataScopeService} 根据启用角色合并得出）。
 * <p>多个角色取并集：公司范围、部门范围、仅本人三者满足其一即可见。</p>
 */
@Data
public class DataScopeFilter {

    /** 是否可查看全部数据（任一角色 data_scope=1） */
    private boolean all;

    /** 当前用户ID，仅本人范围（data_scope=3）时匹配 manager_id */
    private Integer userId;

    /** 可见公司ID集合（data_scope=4 本公司 / 5 指定公司） */
    private Set<Integer> companyIds = new LinkedHashSet<>();

    /** 可见部门ID集合（data_scope=2 本部门及以下 / 6 指定部门及以下，含子部门） */
    private Set<Integer> deptIds = new LinkedHashSet<>();

    /** 是否包含仅本人数据（data_scope=3） */
    private boolean selfOnly;

    /** 无任何有效范围时不会匹配任何数据 */
    public boolean isEmpty() {
        return !all && !selfOnly && companyIds.isEmpty() && deptIds.isEmpty();
    }
}
