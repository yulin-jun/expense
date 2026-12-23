package com.expense.dict.common;

/**
 * 字典下拉选项：直接作为接口响应元素返回前端。
 *
 * @param code  提交值（与 {@link CodeDict#getCode()} 一致）
 * @param label 展示文案
 */
public record DictOption(Object code, String label) {
}
