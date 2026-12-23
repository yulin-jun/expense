package com.expense.dto.system;

import lombok.Data;

import java.util.List;

/** 给人员分配角色（全量覆盖） */
@Data
public class RoleAssignRequest {
    private List<Integer> roleIds;
}
