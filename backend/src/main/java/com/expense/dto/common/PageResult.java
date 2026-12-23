package com.expense.dto.common;

import java.util.ArrayList;
import java.util.List;

/** 分页结果：{ total, records } */
public class PageResult<T> {
    private long total;
    private List<T> records;

    public PageResult() {
        this.records = new ArrayList<>();
    }

    public PageResult(long total, List<T> records) {
        this.total = total;
        this.records = records == null ? new ArrayList<>() : records;
    }

    public long getTotal() {
        return total;
    }

    public void setTotal(long total) {
        this.total = total;
    }

    public List<T> getRecords() {
        return records;
    }

    public void setRecords(List<T> records) {
        this.records = records;
    }
}
