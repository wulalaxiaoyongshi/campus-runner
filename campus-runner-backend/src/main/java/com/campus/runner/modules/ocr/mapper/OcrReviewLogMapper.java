package com.campus.runner.modules.ocr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.ocr.entity.OcrReviewLog;
import org.apache.ibatis.annotations.Mapper;

/**
 * OCR 人工复核日志 Mapper。
 */
@Mapper
public interface OcrReviewLogMapper extends BaseMapper<OcrReviewLog> {
}