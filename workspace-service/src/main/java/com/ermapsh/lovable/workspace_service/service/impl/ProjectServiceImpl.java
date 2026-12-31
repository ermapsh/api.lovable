package com.ermapsh.lovable.workspace_service.service.impl;

import com.ermapsh.lovable.common_lib.dto.PlanDto;
import com.ermapsh.lovable.common_lib.enums.ProjectPermission;
import com.ermapsh.lovable.common_lib.enums.ProjectRole;
import com.ermapsh.lovable.common_lib.error.BadRequestException;
import com.ermapsh.lovable.common_lib.error.ResourceNotFoundException;
import com.ermapsh.lovable.common_lib.security.AuthUtil;
import com.ermapsh.lovable.workspace_service.client.AccountClient;
import com.ermapsh.lovable.workspace_service.dto.project.ProjectRequest;
import com.ermapsh.lovable.workspace_service.dto.project.ProjectResponse;
import com.ermapsh.lovable.workspace_service.dto.project.ProjectSummaryResponse;
import com.ermapsh.lovable.workspace_service.entity.Project;
import com.ermapsh.lovable.workspace_service.entity.ProjectMember;
import com.ermapsh.lovable.workspace_service.entity.ProjectMemberId;
import com.ermapsh.lovable.workspace_service.mapper.ProjectMapper;
import com.ermapsh.lovable.workspace_service.repository.ProjectMemberRepository;
import com.ermapsh.lovable.workspace_service.repository.ProjectRepository;
import com.ermapsh.lovable.workspace_service.security.SecurityExpressions;
import com.ermapsh.lovable.workspace_service.service.ProjectService;
import com.ermapsh.lovable.workspace_service.service.ProjectTemplateService;
import io.minio.GetObjectArgs;
import io.minio.ListObjectsArgs;
import io.minio.MinioClient;
import io.minio.Result;
import io.minio.messages.Item;
import jakarta.transaction.Transactional;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

import java.io.IOException;
import java.io.InputStream;
import java.time.Instant;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

@Service
@RequiredArgsConstructor
@FieldDefaults(makeFinal = true, level = AccessLevel.PRIVATE)
@Transactional
public class ProjectServiceImpl implements ProjectService {

    private static final String PROJECT_BUCKET = "projects";

    ProjectRepository projectRepository;
    ProjectMapper projectMapper;
    ProjectMemberRepository projectMemberRepository;
    AuthUtil authUtil;
    ProjectTemplateService projectTemplateService;
    AccountClient accountClient;
    SecurityExpressions securityExpressions;
    MinioClient minioClient;

    @Override
    public ProjectResponse createProject(ProjectRequest request) {

        if(!canCreateProject()) {
            throw new BadRequestException("User cannot create a New project with current Plan, Upgrade plan now.");
        }

        Long ownerUserId = authUtil.getCurrentUserId();

        Project project = Project.builder()
                .name(request.name())
                .isPublic(false)
                .build();
        project = projectRepository.save(project);

        ProjectMemberId projectMemberId = new ProjectMemberId(project.getId(), ownerUserId);
        ProjectMember projectMember = ProjectMember.builder()
                .id(projectMemberId)
                .projectRole(ProjectRole.OWNER)
                .acceptedAt(Instant.now())
                .invitedAt(Instant.now())
                .project(project)
                .build();
        projectMemberRepository.save(projectMember);

        projectTemplateService.initializeProjectFromTemplate(project.getId());

        return projectMapper.toProjectResponse(project);
    }

    @Override
    public List<ProjectSummaryResponse> getUserProjects() {
        Long userId = authUtil.getCurrentUserId();
        var projectsWithRoles = projectRepository.findAllAccessibleByUser(userId);
        return projectsWithRoles.stream()
                .map(p -> projectMapper.toProjectSummaryResponse(p.getProject(), p.getRole()))
                .toList();
    }

    @Override
    @PreAuthorize("@security.canViewProject(#projectId)")
    public ProjectSummaryResponse getUserProjectById(Long projectId) {
        Long userId = authUtil.getCurrentUserId();

        var projectWithRole = projectRepository.findAccessibleProjectByIdWithRole(projectId, userId)
                .orElseThrow(() -> new BadRequestException("Project Not Found"));

        return projectMapper.toProjectSummaryResponse(projectWithRole.getProject(), projectWithRole.getRole());
    }

    @Override
    @PreAuthorize("@security.canEditProject(#projectId)")
    public ProjectResponse updateProject(Long projectId, ProjectRequest request) {
        Long userId = authUtil.getCurrentUserId();
        Project project = getAccessibleProjectById(projectId, userId);

        project.setName(request.name());
        project = projectRepository.save(project);

        return projectMapper.toProjectResponse(project);
    }

    @Override
    @PreAuthorize("@security.canDeleteProject(#projectId)")
    public void softDelete(Long projectId) {
        Long userId = authUtil.getCurrentUserId();
        Project project = getAccessibleProjectById(projectId, userId);

        project.setDeletedAt(Instant.now());
        projectRepository.save(project);
    }

    @Override
    public boolean hasPermission(Long projectId, ProjectPermission permission) {
        return securityExpressions.hasPermission(projectId, permission);
    }

    @Override
    public StreamingResponseBody downloadProjectAsZip(Long projectId) {

        Long userId = authUtil.getCurrentUserId();

        // Validate project access
        getAccessibleProjectById(projectId, userId);

        String prefix = projectId + "/";

        return outputStream -> {
            try (ZipOutputStream zipOut = new ZipOutputStream(outputStream)) {

                Iterable<Result<Item>> objects = minioClient.listObjects(
                        ListObjectsArgs.builder()
                                .bucket(PROJECT_BUCKET)
                                .prefix(prefix)
                                .recursive(true)
                                .build()
                );

                for (Result<Item> result : objects) {

                    Item item = result.get();

                    if (item.isDir()) {
                        continue;
                    }

                    String objectName = item.objectName();

                    if (!objectName.startsWith(prefix)) {
                        continue;
                    }

                    String filePath = objectName.substring(prefix.length());

                    if (filePath.isBlank()) {
                        continue;
                    }

                    zipOut.putNextEntry(new ZipEntry(filePath));

                    try (InputStream inputStream = minioClient.getObject(
                            GetObjectArgs.builder()
                                    .bucket(PROJECT_BUCKET)
                                    .object(objectName)
                                    .build()
                    )) {
                        inputStream.transferTo(zipOut);
                    }

                    zipOut.closeEntry();
                }

                zipOut.finish();

            } catch (Exception e) {
                throw new IOException(
                        "Failed to download project ZIP: " + projectId, e
                );
            }
        };
    }

    ///  INTERNAL FUNCTIONS
    public Project getAccessibleProjectById(Long projectId, Long userId) {
        return projectRepository.findAccessibleProjectById(projectId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Project", projectId.toString()));
    }

    private boolean canCreateProject() {
        Long userId = authUtil.getCurrentUserId();
        if (userId == null) {
            return false;
        }
        PlanDto plan = accountClient.getCurrentSubscribedPlanByUser();

        int maxAllowed = plan.maxProjects();
        int ownedCount = projectMemberRepository.countProjectOwnedByUser(userId);

        return ownedCount < maxAllowed;
    }
}
