package com.expense.service;

import com.expense.dto.DeptSaveRequest;
import com.expense.dto.DeptVo;
import com.expense.entity.Department;

/** 部门管理（机构树中的部门节点增删改查） */
public interface DeptService {

    DeptVo detail(Integer id);

    Department create(DeptSaveRequest req);

    void update(Integer id, DeptSaveRequest req);

    void delete(Integer id);
}
