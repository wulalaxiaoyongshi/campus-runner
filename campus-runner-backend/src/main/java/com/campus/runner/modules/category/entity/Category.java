package com.campus.runner.modules.category.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 跑腿订单分类实体。
 * 对应数据库表：category
 * 技术点：
 * 1. @TableName：MyBatis-Plus 表映射。
 * 2. @TableId：主键自增。
 * 3. @TableLogic：逻辑删除。
 * 4. BigDecimal：金额字段必须使用 BigDecimal，不能使用 double。
 */
@Data
@TableName("category")
public class Category implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键 ID。
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 学校 ID。
     */
    private Long schoolId;

    /**
     * 校区 ID。
     */
    private Long campusId;

    /**
     * 分类编码：
     * EXPRESS、TAKEOUT、DELIVERY、AGENCY、OTHER。
     */
    private String categoryCode;

    /**
     * 分类名称。
     */
    private String categoryName;

    /**
     * 分类图标 URL。
     */
    private String categoryIcon;

    /**
     * 最低跑腿费。
     */
    private BigDecimal minFee;

    /**
     * 最高跑腿费。
     */
    private BigDecimal maxFee;

    /**
     * 分类状态：0 禁用，1 启用。
     */
    private Integer categoryStatus;

    /**
     * 排序号。
     */
    private Integer sortNo;

    /**
     * 分类说明。
     */
    private String description;

    /**
     * 创建时间。
     */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /**
     * 更新时间。
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /**
     * 创建人 ID。
     */
    @TableField(fill = FieldFill.INSERT)
    private Long createUser;

    /**
     * 更新人 ID。
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Long updateUser;

    /**
     * 逻辑删除：0 未删除，删除后写入时间戳。
     */
    @TableLogic(value = "0", delval = "UNIX_TIMESTAMP()")
    private Long deleted;
}