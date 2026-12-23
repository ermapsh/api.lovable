package com.ermapsh.lovable.workspace_service.dto.member;

import com.ermapsh.lovable.common_lib.enums.ProjectRole;
import jakarta.validation.constraints.NotNull;

public record UpdateMemberRoleRequest(
        @NotNull ProjectRole role) {
}
