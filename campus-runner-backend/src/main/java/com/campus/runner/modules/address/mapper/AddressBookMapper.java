package com.campus.runner.modules.address.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.address.entity.AddressBook;
import org.apache.ibatis.annotations.Mapper;

/**
 * 用户地址簿 Mapper。
 */
@Mapper
public interface AddressBookMapper extends BaseMapper<AddressBook> {
}