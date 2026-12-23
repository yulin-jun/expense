package com.expense.dto.system;

import lombok.Data;

/** 人员下拉项（负责人选择） */
@Data
public class UserOption {
    private Integer id;
    private String username;
    private String realName;
    private Integer deptId;
    private String deptName;
    private Integer companyId;
    private String companyName;
}
