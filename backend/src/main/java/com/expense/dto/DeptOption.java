package com.expense.dto;

import lombok.Data;

/** 部门下拉项 */
@Data
public class DeptOption {
    private Integer id;
    private String deptCode;
    private String deptName;
}
