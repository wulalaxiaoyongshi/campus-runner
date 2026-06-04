package com.campus.runner.modules.file.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.file.entity.FileResource;
import org.apache.ibatis.annotations.Mapper;

/**
 * 文件资源 Mapper。
 *
 * 当前模块使用 MyBatis-Plus Wrapper 查询即可，
 * 暂不需要 XML。
 */
@Mapper
public interface FileResourceMapper extends BaseMapper<FileResource> {
}