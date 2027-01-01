package com.campus.runner.modules.ai.operations.context;

import com.campus.runner.common.auth.PermissionCodeConstant;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.admin.entity.AdminUser;
import com.campus.runner.modules.admin.mapper.AdminUserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 必须在进入异步线程前调用，固化管理员身份、权限与数据范围。
 */
@Component
@RequiredArgsConstructor
public class OpsAdminContextService {

    private static final Integer ENABLED = 1;
    private static final Integer SUPER_ADMIN = 1;

    private final AdminUserMapper adminUserMapper;

    public OpsAdminContext current() {
        Object loginId = StpKit.ADMIN.getLoginId();
        if (loginId == null) {
            throw new BusinessException(ErrorCodeEnum.UNAUTHORIZED);
        }

        Long adminId = Long.valueOf(loginId.toString());
        AdminUser admin = adminUserMapper.selectById(adminId);
        if (admin == null || isDeleted(admin.getDeleted())) {
            throw new BusinessException(
                    ErrorCodeEnum.FORBIDDEN,
                    "管理员不存在"
            );
        }
        if (!ENABLED.equals(admin.getAdminStatus())) {
            throw new BusinessException(
                    ErrorCodeEnum.FORBIDDEN,
                    "管理员账号已禁用"
            );
        }

        boolean superAdmin = SUPER_ADMIN.equals(
                admin.getSuperAdminFlag()
        );
        Set<String> permissions = new HashSet<>();
        if (superAdmin) {
            permissions.add(PermissionCodeConstant.ALL);
        } else {
            List<String> values = StpKit.ADMIN.getPermissionList();
            if (values != null) {
                permissions.addAll(values);
            }
        }

        return OpsAdminContext.builder()
                .adminId(admin.getId())
                .username(admin.getUsername())
                .schoolId(admin.getSchoolId())
                .campusId(admin.getCampusId())
                .superAdmin(superAdmin)
                .permissions(Set.copyOf(permissions))
                .build();
    }

    private boolean isDeleted(Long deleted) {
        return deleted != null && deleted != 0L;
    }
}
