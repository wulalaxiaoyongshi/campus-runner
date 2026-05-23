package com.campus.runner.modules.runner.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.runner.entity.RunnerApplication;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 跑腿员申请 Mapper。
 */
@Mapper
public interface RunnerApplicationMapper extends BaseMapper<RunnerApplication> {

    /**
     * 查询用户最近一次跑腿员申请。
     *
     * @param userId 用户 ID
     * @return 最近一次跑腿员申请
     */
    RunnerApplication selectLatestByUserId(@Param("userId") Long userId);
}