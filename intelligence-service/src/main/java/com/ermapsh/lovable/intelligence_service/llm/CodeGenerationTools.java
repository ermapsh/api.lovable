package com.ermapsh.lovable.intelligence_service.llm;

import com.ermapsh.lovable.intelligence_service.client.WorkspaceClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@RequiredArgsConstructor
@Slf4j
public class CodeGenerationTools {

    private static final int MAX_CHARS_PER_FILE = 40_000;

    private final Long projectId;
    private final WorkspaceClient workspaceClient;

    @Tool(
            name = "read_files",
            description = "Read the content of existing files from the workspace. Only pass relative paths that appear in FILE_TREE."
    )
    public List<String> readFiles(
            @ToolParam(description = "List of relative file paths from FILE_TREE, e.g. [\"src/App.tsx\"]")
            List<String> paths
    ) {
        long startTime = System.currentTimeMillis();

        if (paths == null || paths.isEmpty()) {
            log.warn("Tool read_files called with empty paths | ProjectId: {}", projectId);
            return List.of("No file paths provided.");
        }

        Set<String> uniquePaths = new LinkedHashSet<>(paths);
        log.info("Tool execution started: read_files | ProjectId: {} | Files: {}", projectId, uniquePaths);

        List<String> result = new ArrayList<>(uniquePaths.size());
        int succeeded = 0;

        for (String rawPath : uniquePaths) {
            String cleanPath = sanitizePath(rawPath);
            if (cleanPath == null) {
                result.add(String.format("--- ERROR READING FILE: %s ---\nInvalid or unsafe path", rawPath));
                continue;
            }

            try {
                String content = workspaceClient.getFileContent(projectId, cleanPath);
                if (content != null && content.length() > MAX_CHARS_PER_FILE) {
                    content = content.substring(0, MAX_CHARS_PER_FILE) + "\n... [TRUNCATED]";
                }

                result.add(String.format(
                        "--- START OF FILE: %s ---\n%s\n--- END OF FILE ---",
                        cleanPath,
                        content == null ? "" : content
                ));
                succeeded++;
            } catch (Exception e) {
                log.warn("Failed reading file | ProjectId: {} | Path: {} | Error: {}", projectId, cleanPath, e.getMessage());
                result.add(String.format("--- ERROR READING FILE: %s ---\n%s", cleanPath, e.getMessage()));
            }
        }

        log.info(
                "Tool execution completed: read_files | ProjectId: {} | Succeeded: {}/{} | Duration: {} ms",
                projectId,
                succeeded,
                uniquePaths.size(),
                System.currentTimeMillis() - startTime
        );

        return result;
    }

    private String sanitizePath(String rawPath) {
        if (rawPath == null || rawPath.isBlank()) {
            return null;
        }
        String normalized = rawPath.replace('\\', '/').replaceAll("^/+", "");
        Path p = Path.of(normalized).normalize();
        if (p.isAbsolute() || p.startsWith("..")) {
            return null;
        }
        return p.toString().replace('\\', '/');
    }
}