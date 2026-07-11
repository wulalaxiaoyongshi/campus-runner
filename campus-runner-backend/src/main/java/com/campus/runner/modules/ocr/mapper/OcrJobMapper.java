package com.campus.runner.modules.ocr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.ocr.entity.OcrJob;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * OCR 任务 Mapper。
 */
@Mapper
public interface OcrJobMapper extends BaseMapper<OcrJob> {

    /**
     * 根据 ID 查询并加行锁。
     *
     * 使用场景：
     * 1. 人工复核。
     * 2. 重新执行。
     * 3. 重试任务。
     *
     * 原理：
     * SELECT ... FOR UPDATE 会在当前事务中锁住该行，
     * 防止两个管理员或两个请求同时修改同一个 OCR 任务状态。
     */
    @Select("""
            SELECT *
            FROM ocr_job
            WHERE id = #{id}
              AND deleted = 0
            FOR UPDATE
            """)
    OcrJob selectByIdForUpdate(@Param("id") Long id);
}