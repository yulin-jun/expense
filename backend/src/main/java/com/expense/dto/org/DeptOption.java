package com.expense.dto.org;

import lombok.Data;

/** 部门下拉项 / 组织树节点数据源 */
@Data
public class DeptOption {
    private Integer id;
    private String deptCode;
    private String deptName;
    private Integer companyId;
    private String companyName;
    private Integer parentId;
    /** 0启用 1停用 */
    private Integer status;
}
