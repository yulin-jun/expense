package com.expense.dto.system;

import lombok.Data;

/** 启用/禁用人员：0 正常 1 禁用 */
@Data
public class StatusRequest {
    private Integer status;
}
