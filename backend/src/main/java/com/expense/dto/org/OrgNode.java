package com.expense.dto.org;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/** 左侧组织树节点：公司（根）→ 部门（多级） */
@Data
public class OrgNode {
    /** 前端树节点唯一键：company-{id} / dept-{id} */
    private String key;
    private Integer id;
    /** company：公司节点；dept：部门节点 */
    private String type;
    private String name;
    /** 所属公司ID（公司节点为自身ID，部门节点为公司ID） */
    private Integer companyId;
    /** 0启用 1停用 */
    private Integer status;
    private List<OrgNode> children = new ArrayList<>();
}
