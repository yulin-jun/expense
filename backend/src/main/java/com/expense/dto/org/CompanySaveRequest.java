package com.expense.dto.org;

import lombok.Data;

/** 新建 / 修改公司请求 */
@Data
public class CompanySaveRequest {
    private String companyCode;
    private String companyName;
    private String contactPerson;
    private String phone;
    private String address;
    private Integer status;
}
