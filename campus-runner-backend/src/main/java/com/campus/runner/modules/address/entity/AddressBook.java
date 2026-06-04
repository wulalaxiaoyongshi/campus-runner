package com.campus.runner.modules.address.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 用户地址簿实体。
 *
 * 对应数据库表：address_book。
 */
@Data
@TableName("address_book")
public class AddressBook implements Serializable {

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
     * 用户 ID。
     */
    private Long userId;

    /**
     * 联系人姓名。
     */
    private String contactName;

    /**
     * 联系人手机号。
     */
    private String contactPhone;

    /**
     * 校园地点 ID。
     */
    private Long locationId;

    /**
     * 地点名称快照。
     */
    private String locationName;

    /**
     * 详细地址。
     */
    private String addressDetail;

    /**
     * 是否默认地址：0否，1是。
     */
    private Integer defaultFlag;

    /**
     * 地址状态：0禁用，1启用。
     */
    private Integer addressStatus;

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
     * 逻辑删除。
     */
    @TableLogic(value = "0", delval = "UNIX_TIMESTAMP()")
    private Long deleted;
}