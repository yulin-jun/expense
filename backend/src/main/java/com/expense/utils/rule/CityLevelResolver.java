package com.expense.utils.rule;

import java.util.List;

/**
 * 城市级别推断：报销明细仅存城市文本，按内置城市分级映射为 expense_standard.city_level。
 * <p>未填写城市返回 0（不限），通常匹配不到具体城市标准，费用标准类规则将跳过该明细。</p>
 */
public final class CityLevelResolver {

    private CityLevelResolver() {
    }

    private static final List<String> FIRST_TIER = List.of("北京", "上海", "广州", "深圳");

    private static final List<String> SECOND_TIER = List.of(
            "天津", "重庆", "杭州", "南京", "苏州", "武汉", "成都", "西安", "郑州", "长沙",
            "青岛", "宁波", "厦门", "大连", "沈阳", "长春", "哈尔滨", "济南", "合肥", "福州",
            "昆明", "贵阳", "南宁", "南昌", "太原", "石家庄", "兰州", "海口", "乌鲁木齐", "呼和浩特",
            "银川", "西宁", "拉萨", "无锡", "佛山", "东莞", "珠海", "温州", "泉州", "常州",
            "徐州", "南通", "嘉兴", "绍兴", "中山", "惠州", "烟台", "潍坊", "唐山", "洛阳",
            "金华", "台州", "漳州", "保定", "廊坊");

    /** 返回 CityLevel 编码：0 不限 / 1 一线 / 2 二线 / 3 其他 */
    public static Integer resolve(String city) {
        if (city == null || city.isBlank()) {
            return 0;
        }
        String c = city.trim();
        for (String item : FIRST_TIER) {
            if (c.contains(item)) {
                return 1;
            }
        }
        for (String item : SECOND_TIER) {
            if (c.contains(item)) {
                return 2;
            }
        }
        return 3;
    }
}
