package com.expense.service.org;

import com.expense.dto.org.OrgNode;

import java.util.List;

/** 组织树：按当前用户数据权限返回可见的公司/部门层级 */
public interface OrgService {

    /**
     * 按当前用户数据权限返回可见的公司/部门层级
     * @param includeDisabled 是否包含停用机构（机构管理页需要编辑停用机构）
     * @param companyWide 是否按公司整体返回：true 时只要用户对某公司有权限（任意数据范围折算到该公司），
     *                    即返回该公司完整的部门层级；false 时部门范围仅返回授权部门
     */
    List<OrgNode> tree(boolean includeDisabled, boolean companyWide);
}
