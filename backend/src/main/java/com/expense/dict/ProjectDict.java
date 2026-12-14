package com.expense.dict;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 项目模块字典（对应 project 表）。
 */
public final class ProjectDict {

    private ProjectDict() {
    }

    /** 项目状态：project.status */
    @Getter
    @AllArgsConstructor
    public enum ProjectStatus implements CodeDict<Integer> {
        RUNNING(0, "进行中"),
        FINISHED(1, "已结项"),
        PAUSED(2, "已暂停");

        private final Integer code;
        private final String label;

        /** 是否可继续归集报销费用：结项/暂停的项目不接受新单据 */
        public boolean acceptClaim() {
            return this == RUNNING;
        }
    }
}
