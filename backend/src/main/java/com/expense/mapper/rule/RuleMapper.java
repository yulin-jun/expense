package com.expense.mapper.rule;

import com.expense.entity.rule.Rule;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * 审核规则 Mapper。
 */
@Mapper
public interface RuleMapper {

    /** 列表筛选条件：page 与 count 共用 */
    String PAGE_WHERE = """
            <where>
                data_delete_flag = 0
                <if test="ruleCode != null and ruleCode != ''">
                    and rule_code like concat('%', #{ruleCode}, '%')
                </if>
                <if test="ruleName != null and ruleName != ''">
                    and rule_name like concat('%', #{ruleName}, '%')
                </if>
                <if test="ruleCategory != null">
                    and rule_category = #{ruleCategory}
                </if>
                <if test="status != null">
                    and status = #{status}
                </if>
            </where>
            """;

    @Select("""
            <script>
            select * from rule
            where data_delete_flag = 0
              and rule_code in
              <foreach collection="codes" item="code" open="(" separator="," close=")">
                  #{code}
              </foreach>
            order by priority, id
            </script>
            """)
    List<Rule> selectByCodes(@Param("codes") List<String> codes);

    @Select("""
            <script>
            select * from rule
            """ + PAGE_WHERE + """
            order by priority, id
            limit #{offset}, #{pageSize}
            </script>
            """)
    List<Rule> page(@Param("ruleCode") String ruleCode, @Param("ruleName") String ruleName,
                    @Param("ruleCategory") Integer ruleCategory, @Param("status") Integer status,
                    @Param("offset") int offset, @Param("pageSize") int pageSize);

    @Select("""
            <script>
            select count(*) from rule
            """ + PAGE_WHERE + """
            </script>
            """)
    long count(@Param("ruleCode") String ruleCode, @Param("ruleName") String ruleName,
               @Param("ruleCategory") Integer ruleCategory, @Param("status") Integer status);

    @Select("select * from rule where id = #{id} and data_delete_flag = 0")
    Rule findById(Integer id);

    /** 提交审批时执行：仅取启用规则，按优先级升序 */
    @Select("select * from rule where data_delete_flag = 0 and status = 0 order by priority, id")
    List<Rule> selectEnabled();

    /** 规则编码判重：含已删除规则（唯一索引占用编码） */
    @Select("select id from rule where rule_code = #{ruleCode} limit 1")
    Integer findIdByCode(String ruleCode);

    @Insert("""
            insert into rule(
                rule_code, rule_name, rule_category, claim_type, expression, condition_json, field_scope,
                threshold_amount, threshold_value, action, risk_score, priority, version, status, description,
                data_delete_flag, create_time, update_time
            ) values(
                #{ruleCode}, #{ruleName}, #{ruleCategory}, #{claimType}, #{expression}, #{conditionJson}, #{fieldScope},
                #{thresholdAmount}, #{thresholdValue}, #{action}, #{riskScore}, #{priority}, #{version}, #{status}, #{description},
                0, now(), now()
            )
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(Rule rule);

    @Update("""
            update rule
            set rule_code = #{ruleCode},
                rule_name = #{ruleName},
                rule_category = #{ruleCategory},
                claim_type = #{claimType},
                expression = #{expression},
                condition_json = #{conditionJson},
                field_scope = #{fieldScope},
                threshold_amount = #{thresholdAmount},
                threshold_value = #{thresholdValue},
                action = #{action},
                risk_score = #{riskScore},
                priority = #{priority},
                version = #{version},
                status = #{status},
                description = #{description},
                update_time = now()
            where id = #{id} and data_delete_flag = 0
            """)
    int update(Rule rule);

    @Update("""
            update rule set status = #{status}, update_time = now()
            where id = #{id} and data_delete_flag = 0
            """)
    int updateStatus(@Param("id") Integer id, @Param("status") Integer status);
}
