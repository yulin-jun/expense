package com.expense.dto.org;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;

/** 机构管理 - 部门详情 */
@Data
public class DeptVo {
    private Integer id;
    private String deptCode;
    private String deptName;
    private Integer companyId;
    private String companyName;
    private Integer parentId;
    private String parentName;
    private String ancestors;
    private Integer leaderId;
    private String leaderName;
    private String phone;
    private Integer sortNo;
    /** 0启用 1停用 */
    private Integer status;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
}
