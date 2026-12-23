package com.expense.dict.common;

/**
 * 字典项统一契约。
 * <p>code 为落库值与前后端交互值，label 为界面展示文案。实现类一律为枚举，
 * 通过 {@link DictUtils} 完成枚举列表导出与 code 反查。</p>
 *
 * @param <V> code 类型：数值型字典用 Integer，字符串型字典（如规则运算符）用 String
 */
public interface CodeDict<V> {

    /** 落库值 */
    V getCode();

    /** 展示文案 */
    String getLabel();
}
