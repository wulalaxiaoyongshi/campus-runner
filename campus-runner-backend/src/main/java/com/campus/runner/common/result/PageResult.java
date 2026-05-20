package com.campus.runner.common.result;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 分页返回对象。
 *
 * @param <T> 记录类型
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PageResult<T> {

    /**
     * 当前页码。
     */
    private Long pageNo;

    /**
     * 每页数量。
     */
    private Long pageSize;

    /**
     * 总记录数。
     */
    private Long total;

    /**
     * 当前页数据。
     */
    private List<T> records;

    /**
     * 创建分页结果。
     *
     * @param records  当前页数据
     * @param total    总数
     * @param pageNo   当前页
     * @param pageSize 每页大小
     * @param <T>      数据类型
     * @return 分页结果
     */
    public static <T> PageResult<T> of(List<T> records, Long total, Long pageNo, Long pageSize) {
        return PageResult.<T>builder()
                .records(records)
                .total(total)
                .pageNo(pageNo)
                .pageSize(pageSize)
                .build();
    }
}