package com.expense.mapper.rule;

import com.expense.entity.rule.RuleCondition;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * 规则条件明细 Mapper。
 */
@Mapper
public interface RuleConditionMapper {

    @Select("""
            select * from rule_condition
            where rule_id = #{ruleId} and data_delete_flag = 0
            order by group_no, sort_no, id
            """)
    List<RuleCondition> selectByRuleId(Integer ruleId);

    /** 批量查询多条规则的有效条件（求值引擎使用） */
    @Select("""
            <script>
            select * from rule_condition
            where data_delete_flag = 0 and rule_id in
            <foreach collection="ruleIds" item="ruleId" open="(" separator="," close=")">
                #{ruleId}
            </foreach>
            order by rule_id, group_no, sort_no, id
            </script>
            """)
    List<RuleCondition> selectByRuleIds(@Param("ruleIds") List<Integer> ruleIds);

    /** 全量覆盖保存前，逻辑删除旧条件 */
    @Update("""
            update rule_condition set data_delete_flag = 1, update_time = now()
            where rule_id = #{ruleId} and data_delete_flag = 0
            """)
    int logicalDeleteByRuleId(Integer ruleId);

    @Insert("""
            insert into rule_condition(
                rule_id, group_no, field_name, field_label, operator, field_value,
                value_type, logic_type, sort_no, data_delete_flag, create_time, update_time
            ) values(
                #{ruleId}, #{groupNo}, #{fieldName}, #{fieldLabel}, #{operator}, #{fieldValue},
                #{valueType}, #{logicType}, #{sortNo}, 0, now(), now()
            )
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(RuleCondition condition);
}
