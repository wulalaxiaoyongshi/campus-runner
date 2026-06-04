package com.campus.runner.modules.notice.entity;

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
 * 公告实体。
 *
 * 对应数据库表：notice。
 *
 * 技术点：
 * 1. MyBatis-Plus @TableName 映射表。
 * 2. @TableId 使用数据库自增主键。
 * 3. @TableLogic 逻辑删除。
 * 4. createTime/updateTime/createUser/updateUser 支持自动填充。
 */
@Data
@TableName("notice")
public class Notice implements Serializable {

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
     * 公告标题。
     */
    private String noticeTitle;

    /**
     * 公告内容。
     */
    private String noticeContent;

    /**
     * 公告类型：1普通公告，2系统通知，3规则说明，4活动公告。
     */
    private Integer noticeType;

    /**
     * 公告状态：0草稿，1已发布，2已下线。
     */
    private Integer noticeStatus;

    /**
     * 是否置顶：0否，1是。
     */
    private Integer topFlag;

    /**
     * 发布时间。
     */
    private LocalDateTime publishTime;

    /**
     * 下线时间。
     */
    private LocalDateTime offlineTime;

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
     * 逻辑删除：0未删除。
     */
    @TableLogic(value = "0", delval = "UNIX_TIMESTAMP()")
    private Long deleted;
}