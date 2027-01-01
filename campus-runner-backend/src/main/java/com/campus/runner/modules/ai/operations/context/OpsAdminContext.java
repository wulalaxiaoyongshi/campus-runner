package com.campus.runner.modules.ai.operations.context;

import com.campus.runner.common.auth.PermissionCodeConstant;
import lombok.Builder;

import java.util.Set;

@Builder
public record OpsAdminContext(
        Long adminId,
        String username,
        Long schoolId,
        Long campusId,
        boolean superAdmin,
        Set<String> permissions) {

    public boolean hasPermission(String permissionCode) {
        if (superAdmin) {
            return true;
        }
        if (permissionCode == null || permissionCode.isBlank()) {
            return true;
        }
        return permissions != null
                && (permissions.contains(permissionCode)
                || permissions.contains(PermissionCodeConstant.ALL));
    }
}
