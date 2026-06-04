package com.campus.runner.modules.address.controller;

import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.result.Result;
import com.campus.runner.modules.address.dto.AddressCreateRequest;
import com.campus.runner.modules.address.dto.AddressUpdateRequest;
import com.campus.runner.modules.address.service.AddressBookService;
import com.campus.runner.modules.address.vo.AddressVO;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 小程序地址簿接口。
 */
@Validated
@RestController
@RequestMapping("/app-api/v1/addresses")
@RequiredArgsConstructor
public class AppAddressController {

    private final AddressBookService addressBookService;

    /**
     * 查询我的地址列表。
     */
    @GetMapping
    public Result<List<AddressVO>> listMyAddresses() {
        StpKit.APP.checkLogin();
        return Result.success(addressBookService.listMyAddresses());
    }

    /**
     * 新增地址。
     */
    @PostMapping
    public Result<AddressVO> createAddress(@Valid @RequestBody AddressCreateRequest request) {
        StpKit.APP.checkLogin();
        return Result.success(addressBookService.createAddress(request));
    }

    /**
     * 修改地址。
     */
    @PutMapping("/{addressId}")
    public Result<AddressVO> updateAddress(@PathVariable @Positive(message = "地址ID必须大于0") Long addressId,
                                           @Valid @RequestBody AddressUpdateRequest request) {
        StpKit.APP.checkLogin();
        return Result.success(addressBookService.updateAddress(addressId, request));
    }

    /**
     * 删除地址。
     */
    @DeleteMapping("/{addressId}")
    public Result<Boolean> deleteAddress(@PathVariable @Positive(message = "地址ID必须大于0") Long addressId) {
        StpKit.APP.checkLogin();
        return Result.success(addressBookService.deleteAddress(addressId));
    }

    /**
     * 设置默认地址。
     */
    @PatchMapping("/{addressId}/default")
    public Result<Boolean> setDefaultAddress(@PathVariable @Positive(message = "地址ID必须大于0") Long addressId) {
        StpKit.APP.checkLogin();
        return Result.success(addressBookService.setDefaultAddress(addressId));
    }
}