package com.devconnect.DevConnect.controller;

import com.devconnect.DevConnect.dto.developer.DeveloperResponseDTO;
import com.devconnect.DevConnect.exception.DuplicateResourceException;
import com.devconnect.DevConnect.exception.ResourceNotFoundException;
import com.devconnect.DevConnect.service.DeveloperService;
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

@WebMvcTest(DeveloperController.class)
class DeveloperControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private DeveloperService developerService;

    private DeveloperResponseDTO sampleResponse() {
        DeveloperResponseDTO dto = new DeveloperResponseDTO();
        dto.setId(1L);
        dto.setName("Alice");
        dto.setEmail("alice@example.com");
        dto.setBio("Backend engineer");
        dto.setYearsOfExperience(4.0);
        dto.setGithubUrl("https://github.com/alice");
        dto.setLinkedinUrl("https://linkedin.com/in/alice");
        dto.setSkills(List.of("Java", "Spring Boot"));
        dto.setActiveProjectCount(1);
        return dto;
    }

    @Test
    void createDeveloper_returnsCreated() throws Exception {
        when(developerService.createDeveloper(any())).thenReturn(sampleResponse());

        String body = """
                {
                  "name": "Alice",
                  "email": "alice@example.com",
                  "phoneNumber": "+919876543210",
                  "bio": "Backend engineer",
                  "githubUrl": "https://github.com/alice",
                  "linkedInUrl": "https://linkedin.com/in/alice",
                  "yearsOfExperience": 4.0,
                  "skillIds": [1, 2]
                }
                """;

        mockMvc.perform(post("/api/v1/developers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.skills[0]").value("Java"));
    }

    @Test
    void createDeveloper_conflictReturns409() throws Exception {
        when(developerService.createDeveloper(any()))
                .thenThrow(new DuplicateResourceException("Duplicate"));

        String body = """
                {
                  "name": "Alice",
                  "email": "alice@example.com",
                  "phoneNumber": "+919876543210",
                  "bio": "Backend engineer",
                  "yearsOfExperience": 4.0
                }
                """;

        mockMvc.perform(post("/api/v1/developers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isConflict());
    }

    @Test
    void getDeveloperById_notFoundReturns404() throws Exception {
        when(developerService.getDeveloperById(999L))
                .thenThrow(new ResourceNotFoundException("Developer", "id", 999L));

        mockMvc.perform(get("/api/v1/developers/999"))
                .andExpect(status().isNotFound());
    }

    @Test
    void listAndSearchDevelopers_returnsOk() throws Exception {
        when(developerService.getAllDevelopers()).thenReturn(List.of(sampleResponse()));
        when(developerService.getDevelopersBySkill("Java", null, 10)).thenReturn(List.of(sampleResponse()));
        when(developerService.getDevelopersBySkill("Rust", null, 10)).thenReturn(List.of());

        mockMvc.perform(get("/api/v1/developers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].email").value("alice@example.com"));

        mockMvc.perform(get("/api/v1/developers/search").param("skill", "Java"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Alice"));

        mockMvc.perform(get("/api/v1/developers/search").param("skill", "Rust"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void putAndPatchDeveloper_returnsOk() throws Exception {
        when(developerService.replaceDeveloper(eq(1L), any())).thenReturn(sampleResponse());
        when(developerService.updateDeveloper(eq(1L), any())).thenReturn(sampleResponse());

        String putBody = """
                {
                  "name": "Alice",
                  "email": "alice@example.com",
                  "phoneNumber": "+919876543210",
                  "bio": "Backend engineer",
                  "yearsOfExperience": 4.0
                }
                """;

        mockMvc.perform(put("/api/v1/developers/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(putBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1));

        mockMvc.perform(patch("/api/v1/developers/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bio\": \"Updated\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1));
    }
}
