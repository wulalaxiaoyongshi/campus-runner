package com.campus.runner.modules.message.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 小程序端站内消息响应对象。
 *
 * 安全说明：
 * 1. 不返回 receiverId，防止前端依赖或篡改接收人信息；
 * 2. 不返回 schoolId、campusId；
 * 3. 业务跳转使用 bizType、bizId、bizNo；
 * 4. 消息内容由服务端生成，前端只负责展示。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AppMessageVO {

    /**
     * 消息 ID。
     */
    private Long messageId;

    /**
     * 消息类型。
     */
    private Integer messageType;

    /**
     * 消息类型文本。
     */
    private String messageTypeText;

    /**
     * 消息标题。
     */
    private String messageTitle;

    /**
     * 消息内容。
     */
    private String messageContent;

    /**
     * 关联业务类型：
     * 0 无
     * 1 订单
     * 2 跑腿员申请
     * 3 提现
     * 4 投诉
     */
    private Integer bizType;

    /**
     * 关联业务类型文本。
     */
    private String bizTypeText;

    /**
     * 关联业务 ID。
     */
    private Long bizId;

    /**
     * 关联业务编号。
     */
    private String bizNo;

    /**
     * 阅读状态。
     */
    private Integer readStatus;

    /**
     * 阅读状态文本。
     */
    private String readStatusText;

    /**
     * 首次阅读时间。
     */
    private LocalDateTime readTime;

    /**
     * 消息创建时间。
     */
    private LocalDateTime createTime;
}