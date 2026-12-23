package com.expense.entity.org;

import com.expense.entity.common.BaseEntity;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;

/**
 * 公司表 company
 * <p>多公司隔离的顶层组织，部门挂在公司下，报销按公司整体归集。</p>
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
public class Company extends BaseEntity {

    /** 公司编码 */
    private String companyCode;

    /** 公司名称 */
    private String companyName;

    /** 联系人 */
    private String contactPerson;

    /** 联系电话 */
    private String phone;

    /** 公司地址 */
    private String address;

    /** 显示排序 */
    private Integer sortNo;

    /** 状态：0启用 1停用 */
    private Integer status;
}
