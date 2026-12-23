package com.expense.dict.common;

import java.util.ArrayList;
import java.util.List;

/**
 * 字典工具：枚举字典的统一读写入口。
 * <pre>
 * 取值            DictUtils.label(ClaimDict.ClaimStatus.class, claim.getStatus())
 * 反查枚举        ClaimDict.ClaimStatus s = DictUtils.find(ClaimDict.ClaimStatus.class, 3)
 * 下拉选项        DictUtils.options(ClaimDict.ClaimType.class)
 * 合法性校验      DictUtils.valid(ClaimDict.ClaimType.class, dto.getClaimType())
 * </pre>
 * <p>比较时统一转字符串，因此 Integer 1 与 "1" 均能命中，避免前端传参类型差异导致的空值。</p>
 */
public final class DictUtils {

    private DictUtils() {
    }

    /** 枚举字典全部选项，按枚举声明顺序输出 */
    public static <E extends Enum<E> & CodeDict<?>> List<DictOption> options(Class<E> type) {
        E[] items = type.getEnumConstants();
        List<DictOption> list = new ArrayList<>(items == null ? 0 : items.length);
        if (items != null) {
            for (E item : items) {
                list.add(new DictOption(item.getCode(), item.getLabel()));
            }
        }
        return list;
    }

    /** code 反查枚举，未匹配返回 null */
    public static <E extends Enum<E> & CodeDict<?>> E find(Class<E> type, Object code) {
        if (code == null) {
            return null;
        }
        String target = String.valueOf(code).trim();
        if (target.isEmpty()) {
            return null;
        }
        E[] items = type.getEnumConstants();
        if (items == null) {
            return null;
        }
        for (E item : items) {
            if (String.valueOf(item.getCode()).equals(target)) {
                return item;
            }
        }
        return null;
    }

    /** code 取展示文案，未匹配返回空串（便于直接拼接提示语） */
    public static <E extends Enum<E> & CodeDict<?>> String label(Class<E> type, Object code) {
        E item = find(type, code);
        return item == null ? "" : item.getLabel();
    }

    /** code 是否为该字典的合法取值 */
    public static <E extends Enum<E> & CodeDict<?>> boolean valid(Class<E> type, Object code) {
        return find(type, code) != null;
    }
}
