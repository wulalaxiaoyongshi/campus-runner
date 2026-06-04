package com.campus.runner.modules.category.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.category.entity.Category;
import org.apache.ibatis.annotations.Mapper;

/**
 * 跑腿订单分类 Mapper。
 * 技术点：
 * 1. 继承 MyBatis-Plus BaseMapper。
 * 2. 当前 CRUD 使用 Wrapper 即可，不需要 XML。
 * @author cjy
 */
@Mapper
public interface CategoryMapper extends BaseMapper<Category> {
}