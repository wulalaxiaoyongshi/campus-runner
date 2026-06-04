package com.campus.runner.modules.notice.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.notice.entity.Notice;
import org.apache.ibatis.annotations.Mapper;

/**
 * 公告 Mapper。
 *
 * 当前分页、查询、修改使用 MyBatis-Plus Wrapper 完成，不需要 XML。
 */
@Mapper
public interface NoticeMapper extends BaseMapper<Notice> {
}