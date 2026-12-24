
package com.ermapsh.lovable.workspace_service.controller;

import com.ermapsh.lovable.common_lib.dto.res.ApiResponse;
import com.ermapsh.lovable.workspace_service.dto.member.InviteMemberRequest;
import com.ermapsh.lovable.workspace_service.dto.member.MemberResponse;
import com.ermapsh.lovable.workspace_service.dto.member.UpdateMemberRoleRequest;
import com.ermapsh.lovable.workspace_service.service.ProjectMemberService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/projects/{projectId}/members")
@RequiredArgsConstructor
public class ProjectMemberController {

    private final ProjectMemberService projectMemberService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<MemberResponse>>> getProjectMembers(
            @PathVariable Long projectId
    ) {
        return ApiResponse.ok(
                "Project members fetched successfully",
                projectMemberService.getProjectMembers(projectId)
        );
    }

    @PostMapping
    public ResponseEntity<ApiResponse<MemberResponse>> inviteMember(
            @PathVariable Long projectId,
            @RequestBody @Valid InviteMemberRequest request
    ) {
        return ApiResponse.created(
                "Member invited successfully",
                projectMemberService.inviteMember(projectId, request)
        );
    }

    @PatchMapping("/{memberId}")
    public ResponseEntity<ApiResponse<MemberResponse>> updateMemberRole(
            @PathVariable Long projectId,
            @PathVariable Long memberId,
            @RequestBody @Valid UpdateMemberRoleRequest request
    ) {
        return ApiResponse.ok(
                "Member role updated successfully",
                projectMemberService.updateMemberRole(projectId, memberId, request)
        );
    }

    @DeleteMapping("/{memberId}")
    public ResponseEntity<ApiResponse<Void>> removeMember(
            @PathVariable Long projectId,
            @PathVariable Long memberId
    ) {
        projectMemberService.removeProjectMember(projectId, memberId);

        return ApiResponse.noContent();
    }
}
