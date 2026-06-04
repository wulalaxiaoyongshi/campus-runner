package com.campus.runner.modules.address.service;

import com.campus.runner.modules.address.dto.AddressCreateRequest;
import com.campus.runner.modules.address.dto.AddressUpdateRequest;
import com.campus.runner.modules.address.vo.AddressVO;

import java.util.List;

/**
 * 小程序地址簿业务接口。
 */
public interface AddressBookService {

    /**
     * 查询我的地址列表。
     */
    List<AddressVO> listMyAddresses();

    /**
     * 新增地址。
     */
    AddressVO createAddress(AddressCreateRequest request);

    /**
     * 修改地址。
     */
    AddressVO updateAddress(Long addressId, AddressUpdateRequest request);

    /**
     * 删除地址。
     */
    Boolean deleteAddress(Long addressId);

    /**
     * 设置默认地址。
     */
    Boolean setDefaultAddress(Long addressId);
}