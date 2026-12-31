
package com.ermapsh.lovable.workspace_service.controller;

import com.ermapsh.lovable.common_lib.dto.res.ApiResponse;
import com.ermapsh.lovable.workspace_service.dto.project.DeployResponse;
import com.ermapsh.lovable.workspace_service.dto.project.ProjectRequest;
import com.ermapsh.lovable.workspace_service.dto.project.ProjectResponse;
import com.ermapsh.lovable.workspace_service.dto.project.ProjectSummaryResponse;
import com.ermapsh.lovable.workspace_service.service.DeploymentService;
import com.ermapsh.lovable.workspace_service.service.ProjectService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ContentDisposition;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;
import java.util.List;

@RestController
@RequestMapping("/projects")
@RequiredArgsConstructor
public class ProjectController {

    private final ProjectService projectService;
    private final DeploymentService deploymentService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<ProjectSummaryResponse>>> getMyProjects() {
        return ApiResponse.ok(
                "Projects fetched successfully",
                projectService.getUserProjects()
        );
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<ProjectSummaryResponse>> getProjectById(
            @PathVariable Long id
    ) {
        return ApiResponse.ok(
                "Project fetched successfully",
                projectService.getUserProjectById(id)
        );
    }

    @PostMapping
    public ResponseEntity<ApiResponse<ProjectResponse>> createProject(
            @RequestBody @Valid ProjectRequest request
    ) {
        return ApiResponse.created(
                "Project created successfully",
                projectService.createProject(request)
        );
    }

    @PatchMapping("/{id}")
    public ResponseEntity<ApiResponse<ProjectResponse>> updateProject(
            @PathVariable Long id,
            @RequestBody @Valid ProjectRequest request
    ) {
        return ApiResponse.ok(
                "Project updated successfully",
                projectService.updateProject(id, request)
        );
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteProject(
            @PathVariable Long id
    ) {
        projectService.softDelete(id);

        return ApiResponse.noContent();
    }

    @PostMapping("/{id}/deploy")
    public ResponseEntity<ApiResponse<DeployResponse>> deployProject(
            @PathVariable Long id
    ) {
        return ApiResponse.ok(
                "Project deployment initiated successfully",
                deploymentService.deploy(id)
        );
    }

    @GetMapping("/{id}/files/download-zip")
    public ResponseEntity<StreamingResponseBody> downloadProjectAsZip(
            @PathVariable Long id
    ) {
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename("project-" + id + ".zip")
                                .build()
                                .toString()
                )
                .body(projectService.downloadProjectAsZip(id));
    }
}
