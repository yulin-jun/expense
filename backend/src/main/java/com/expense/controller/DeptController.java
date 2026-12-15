package com.expense.controller;

import com.expense.dto.DeptOption;
import com.expense.entity.Result;
import com.expense.mapper.DepartmentMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 部门下拉：人员管理表单的所属部门选择（登录即可访问） */
@RestController
@RequestMapping("/api/dept")
public class DeptController {

    @Autowired
    private DepartmentMapper departmentMapper;

    @GetMapping("/options")
    public Result<List<DeptOption>> options() {
        return Result.success(departmentMapper.listOptions());
    }
}
