package com.expense.dict.common;

import com.expense.dict.claim.ClaimDict;
import com.expense.dict.claim.FlowDict;
import com.expense.dict.invoice.InvoiceDict;
import com.expense.dict.org.OrgDict;
import com.expense.dict.rule.RuleDict;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 字典注册表：把 7 个模块字典类中的全部枚举汇总成一张扁平表，供接口一次性下发。
 * <p>键为枚举简名（如 {@code ClaimStatus}），保持与前端约定的调用名一致；
 * 若后续出现同名枚举，需改为 {@code 模块名.枚举名} 形式并同步前端。</p>
 * <p>字典不落库，因此该表在类加载时一次性构建，之后只读，无并发问题。</p>
 */
public final class DictRegistry {

    private static final Map<String, List<DictOption>> TABLE = new LinkedHashMap<>();

    static {
        register(CommonDict.class);
        register(OrgDict.class);
        register(ClaimDict.class);
        register(InvoiceDict.class);
        register(RuleDict.class);
        register(FlowDict.class);
    }

    private DictRegistry() {
    }

    /** 收集某个模块字典类下声明的全部枚举 */
    private static void register(Class<?> moduleClass) {
        for (Class<?> inner : moduleClass.getDeclaredClasses()) {
            if (inner.isEnum() && CodeDict.class.isAssignableFrom(inner)) {
                add(inner);
            }
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void add(Class<?> enumType) {
        List<DictOption> options = DictUtils.options((Class) enumType);
        List<DictOption> previous = TABLE.put(enumType.getSimpleName(), Collections.unmodifiableList(options));
        if (previous != null) {
            throw new IllegalStateException("字典名重复：" + enumType.getSimpleName()
                    + "（建议在 DictRegistry 中改用「模块名.枚举名」作为键）");
        }
    }

    /** 全部字典：{ "ClaimStatus": [{"code":0,"label":"草稿"}, ...], ... } */
    public static Map<String, List<DictOption>> all() {
        return Collections.unmodifiableMap(TABLE);
    }

    /** 按枚举简名取单个字典，不存在返回 null */
    public static List<DictOption> list(String name) {
        return name == null ? null : TABLE.get(name.trim());
    }

    /** 已注册的字典名集合，便于排查拼写错误 */
    public static java.util.Set<String> names() {
        return Collections.unmodifiableSet(TABLE.keySet());
    }
}
