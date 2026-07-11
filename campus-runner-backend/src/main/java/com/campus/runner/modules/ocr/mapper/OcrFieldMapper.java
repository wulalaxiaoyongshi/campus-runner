package com.campus.runner.modules.ocr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.ocr.entity.OcrField;
import org.apache.ibatis.annotations.Mapper;

/**
 * OCR 字段识别结果 Mapper。
 */
@Mapper
public interface OcrFieldMapper extends BaseMapper<OcrField> {
}