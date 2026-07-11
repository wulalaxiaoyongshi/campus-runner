package com.campus.runner.modules.location.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * 校园地点字典实体。
 *
 * 对应数据库表：campus_location_dict。
 *
 * 技术点：
 * 1. MyBatis-Plus @TableName 映射表名。
 * 2. @TableId 使用数据库自增主键。
 * 3. @TableLogic 使用逻辑删除。
 * 4. LocalTime 映射 MySQL time 字段。
 */
@Data
@TableName("campus_location_dict")
public class CampusLocationDict implements Serializable {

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
     * 地点编码。
     */
    private String locationCode;

    /**
     * 地点名称。
     */
    private String locationName;

    /**
     * 地点类型：1快递站，2宿舍楼，3教学楼，4食堂，5公共区域。
     */
    private Integer locationType;

    /**
     * 父级地点 ID，0 表示无父级。
     */
    private Long parentId;

    /**
     * 详细地址描述。
     */
    private String addressDetail;
    /**
     * 经度。
     *
     * 用途：
     * 1. 计算取件点到送达点的直线距离。
     * 2. 后续 ETA、智能派单、附近跑腿员推荐都会用。
     */
    private BigDecimal longitude;

    /**
     * 纬度。
     */
    private BigDecimal latitude;

    /**
     * 地理编码。
     *
     * 第一版可以为空，后续做附近地点检索时再使用。
     */
    private String geohash;

    /**
     * 开放时间。
     */
    private LocalTime openTime;

    /**
     * 关闭时间。
     */
    private LocalTime closeTime;

    /**
     * 地点状态：0禁用，1启用。
     */
    private Integer locationStatus;

    /**
     * 排序号。
     */
    private Integer sortNo;

    /**
     * 备注。
     */
    private String remark;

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
     * 逻辑删除：0 未删除。
     */
    @TableLogic(value = "0", delval = "UNIX_TIMESTAMP()")
    private Long deleted;
}