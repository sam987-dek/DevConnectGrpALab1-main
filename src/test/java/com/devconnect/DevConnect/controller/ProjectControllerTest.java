package com.devconnect.DevConnect.controller;

import com.devconnect.DevConnect.dto.developer.DeveloperSummaryDTO;
import com.devconnect.DevConnect.dto.project.ProjectResponseDTO;
import com.devconnect.DevConnect.exception.DuplicateResourceException;
import com.devconnect.DevConnect.exception.ResourceNotFoundException;
import com.devconnect.DevConnect.service.ProjectService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(ProjectController.class)
class ProjectControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ProjectService projectService;

    private ProjectResponseDTO sampleResponse() {
        ProjectResponseDTO dto = new ProjectResponseDTO();
        dto.setId(10L);
        dto.setProjectTitle("DevConnect");
        dto.setDescription("Collaboration API");
        dto.setGithubUrl("https://github.com/alice/devconnect");
        dto.setOwner(new DeveloperSummaryDTO(1L, "Alice", "alice@example.com"));
        dto.setTechStack(List.of("Java", "PostgreSQL"));
        dto.setMembers(List.of());
        return dto;
    }

    @Test
    void createProject_returnsCreated() throws Exception {
        when(projectService.createProject(any())).thenReturn(sampleResponse());

        String body = """
                {
                  "projectTitle": "DevConnect",
                  "description": "Collaboration API",
                  "ownerId": 1,
                  "githubUrl": "https://github.com/alice/devconnect",
                  "techStackSkillIds": [1, 3]
                }
                """;

        mockMvc.perform(post("/api/v1/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.owner.id").value(1));
    }

    @Test
    void createProject_conflictReturns409() throws Exception {
        when(projectService.createProject(any()))
                .thenThrow(new DuplicateResourceException("Duplicate title"));

        String body = """
                {
                  "projectTitle": "DevConnect",
                  "description": "Collaboration API",
                  "ownerId": 1
                }
                """;

        mockMvc.perform(post("/api/v1/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isConflict());
    }

    @Test
    void getProjectById_notFoundReturns404() throws Exception {
        when(projectService.getProjectById(999L))
                .thenThrow(new ResourceNotFoundException("Project", "id", 999L));

        mockMvc.perform(get("/api/v1/projects/999"))
                .andExpect(status().isNotFound());
    }

    @Test
    void listSearchAndByDeveloper_returnsOk() throws Exception {
        when(projectService.getAllProjects()).thenReturn(List.of(sampleResponse()));
        when(projectService.getProjectsBySkill("Java")).thenReturn(List.of(sampleResponse()));
        when(projectService.getProjectsByDeveloperId(1L)).thenReturn(List.of(sampleResponse()));

        mockMvc.perform(get("/api/v1/projects"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].projectTitle").value("DevConnect"));

        mockMvc.perform(get("/api/v1/projects/search").param("skill", "Java"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(10));

        mockMvc.perform(get("/api/v1/projects/developers/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].owner.name").value("Alice"));
    }

    @Test
    void putAndPatchProject_returnsOk() throws Exception {
        when(projectService.replaceProject(eq(10L), any())).thenReturn(sampleResponse());
        when(projectService.updateProject(eq(10L), any())).thenReturn(sampleResponse());

        String putBody = """
                {
                  "projectTitle": "DevConnect",
                  "description": "Collaboration API",
                  "ownerId": 1
                }
                """;

        mockMvc.perform(put("/api/v1/projects/10")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(putBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(10));

        mockMvc.perform(patch("/api/v1/projects/10")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"description\": \"Updated\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(10));
    }
}
