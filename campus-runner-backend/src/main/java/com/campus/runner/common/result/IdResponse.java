package com.campus.runner.common.result;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 通用 ID 响应对象。
 *
 * 对应接口文档中的 IdResponse.data。
 *
 * 返回示例：
 * {
 *   "id": 1
 * }
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class IdResponse {

    /**
     * 新增数据的主键 ID。
     */
    private Long id;

    /**
     * 快速创建 ID 响应对象。
     *
     * @param id 主键 ID
     * @return ID 响应对象
     */
    public static IdResponse of(Long id) {
        return new IdResponse(id);
    }
}