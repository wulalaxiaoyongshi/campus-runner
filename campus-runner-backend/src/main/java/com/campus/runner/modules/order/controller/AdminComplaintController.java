package com.campus.runner.modules.order.controller;

import com.campus.runner.common.auth.PermissionCodeConstant;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.result.PageResult;
import com.campus.runner.common.result.Result;
import com.campus.runner.modules.order.dto.AdminComplaintHandleDTO;
import com.campus.runner.modules.order.dto.AdminComplaintPageQueryDTO;
import com.campus.runner.modules.order.service.AdminComplaintService;
import com.campus.runner.modules.order.vo.AdminComplaintDetailVO;
import com.campus.runner.modules.order.vo.AdminComplaintHandleVO;
import com.campus.runner.modules.order.vo.AdminComplaintPageVO;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 管理端投诉处理接口。
 */
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin-api/v1/complaints")
public class AdminComplaintController {

    private final AdminComplaintService adminComplaintService;

    /**
     * 分页查询投诉。
     */
    @GetMapping
    public Result<PageResult<AdminComplaintPageVO>>
    pageComplaints(
            @Valid AdminComplaintPageQueryDTO queryDTO) {

        StpKit.ADMIN.checkLogin();

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin.COMPLAINT_LIST
        );

        return Result.success(
                adminComplaintService.pageComplaints(
                        queryDTO
                )
        );
    }

    /**
     * 查询投诉详情。
     */
    @GetMapping("/{complaintId}")
    public Result<AdminComplaintDetailVO>
    getComplaintDetail(
            @PathVariable
            @Positive(message = "投诉ID必须大于0")
            Long complaintId) {

        StpKit.ADMIN.checkLogin();

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin.COMPLAINT_DETAIL
        );

        return Result.success(
                adminComplaintService.getComplaintDetail(
                        complaintId
                )
        );
    }

    /**
     * 管理员处理投诉。
     */
    @PostMapping("/{complaintId}/handle")
    public Result<AdminComplaintHandleVO>
    handleComplaint(
            @PathVariable
            @Positive(message = "投诉ID必须大于0")
            Long complaintId,
            @Valid @RequestBody
            AdminComplaintHandleDTO handleDTO) {

        StpKit.ADMIN.checkLogin();

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin.COMPLAINT_HANDLE
        );

        return Result.success(
                adminComplaintService.handleComplaint(
                        complaintId,
                        handleDTO
                )
        );
    }
}