package com.campus.runner.modules.withdraw.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.withdraw.entity.WithdrawRecord;
import org.apache.ibatis.annotations.Mapper;

/**
 * 提现记录 Mapper。
 *
 * 当前不需要 XML。
 * 状态和乐观锁更新由 LambdaUpdateWrapper 完成。
 */
@Mapper
public interface WithdrawRecordMapper
        extends BaseMapper<WithdrawRecord> {
}