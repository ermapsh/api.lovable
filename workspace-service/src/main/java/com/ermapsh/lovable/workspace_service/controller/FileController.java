package com.ermapsh.lovable.workspace_service.controller;

import com.ermapsh.lovable.common_lib.dto.FileTreeDto;
import com.ermapsh.lovable.common_lib.dto.res.ApiResponse;
import com.ermapsh.lovable.workspace_service.service.ProjectFileService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/projects/{projectId}/files")
public class FileController {

    private final ProjectFileService projectFileService;

    @GetMapping
    public ResponseEntity<ApiResponse<FileTreeDto>> getFileTree(
            @PathVariable Long projectId
    ) {
        return ApiResponse.ok(
                "File tree fetched successfully",
                projectFileService.getFileTree(projectId)
        );
    }

    @GetMapping("/content")
    public ResponseEntity<ApiResponse<String>> getFile(
            @PathVariable Long projectId,
            @RequestParam String path
    ) {
        return ApiResponse.ok(
                "File content fetched successfully",
                projectFileService.getFileContent(projectId, path)
        );
    }
}