package com.devconnect.DevConnect.service.Impl;

import com.devconnect.DevConnect.dto.project.CreateProjectRequestDTO;
import com.devconnect.DevConnect.dto.project.PatchProjectRequestDTO;
import com.devconnect.DevConnect.dto.project.ProjectMemberRequestDTO;
import com.devconnect.DevConnect.dto.project.ProjectResponseDTO;
import com.devconnect.DevConnect.dto.project.UpdateProjectRequestDTO;
import com.devconnect.DevConnect.exception.DuplicateResourceException;
import com.devconnect.DevConnect.exception.ResourceNotFoundException;
import com.devconnect.DevConnect.model.Developer;
import com.devconnect.DevConnect.model.Project;
import com.devconnect.DevConnect.model.ProjectMember;
import com.devconnect.DevConnect.model.ProjectMemberRole;
import com.devconnect.DevConnect.model.Skill;
import com.devconnect.DevConnect.repository.DeveloperRepository;
import com.devconnect.DevConnect.repository.ProjectRepository;
import com.devconnect.DevConnect.service.SkillService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProjectServiceImplTest {

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private DeveloperRepository developerRepository;

    @Mock
    private SkillService skillService;

    @InjectMocks
    private ProjectServiceImpl projectService;

    private Developer owner;
    private Developer contributor;
    private Skill javaSkill;
    private Project existingProject;

    @BeforeEach
    void setUp() {
        owner = new Developer("Alice", "alice@example.com", "+919876543210");
        owner.setDeveloperId(1L);

        contributor = new Developer("Bob", "bob@example.com", "+919876543211");
        contributor.setDeveloperId(2L);

        javaSkill = new Skill("Java", "Language");
        javaSkill.setId(1L);

        existingProject = new Project();
        existingProject.setProjectId(100L);
        existingProject.setProjectTitle("DevConnect");
        existingProject.setDescription("Developer collaboration platform");
        existingProject.setGithubUrl("https://github.com/alice/devconnect");
        existingProject.setOwner(owner);
        existingProject.setTechStack(List.of(javaSkill));
        existingProject.addMembers(List.of(new ProjectMember(contributor, existingProject, ProjectMemberRole.CONTRIBUTOR)));
    }

    @Test
    void createProject_success() {
        CreateProjectRequestDTO request = new CreateProjectRequestDTO();
        request.setProjectTitle("DevConnect");
        request.setDescription("Developer collaboration platform");
        request.setOwnerId(1L);
        request.setGithubUrl("https://github.com/alice/devconnect");
        request.setTechStackSkillIds(List.of(1L));
        request.setMembers(List.of(new ProjectMemberRequestDTO(2L, ProjectMemberRole.CONTRIBUTOR)));

        when(developerRepository.findById(1L)).thenReturn(Optional.of(owner));
        when(developerRepository.findById(2L)).thenReturn(Optional.of(contributor));
        when(projectRepository.existsByProjectTitleIgnoreCaseAndOwnerDeveloperId("DevConnect", 1L))
                .thenReturn(false);
        when(skillService.resolveSkillsByIds(List.of(1L))).thenReturn(List.of(javaSkill));
        when(projectRepository.save(any(Project.class))).thenAnswer(inv -> {
            Project saved = inv.getArgument(0);
            saved.setProjectId(100L);
            return saved;
        });

        ProjectResponseDTO response = projectService.createProject(request);

        assertEquals(100L, response.getId());
        assertEquals("DevConnect", response.getProjectTitle());
        assertEquals(1L, response.getOwner().getId());
        assertEquals(List.of("Java"), response.getTechStack());
        assertEquals(1, response.getMembers().size());
        assertEquals(2L, response.getMembers().get(0).getDeveloperId());
    }

    @Test
    void createProject_duplicateTitleForOwnerThrowsConflict() {
        CreateProjectRequestDTO request = new CreateProjectRequestDTO();
        request.setProjectTitle("DevConnect");
        request.setOwnerId(1L);

        when(developerRepository.findById(1L)).thenReturn(Optional.of(owner));
        when(projectRepository.existsByProjectTitleIgnoreCaseAndOwnerDeveloperId("DevConnect", 1L))
                .thenReturn(true);

        assertThrows(DuplicateResourceException.class, () -> projectService.createProject(request));
        verify(projectRepository, never()).save(any());
    }

    @Test
    void getProjectsByDeveloperId_unknownDeveloperThrowsNotFound() {
        when(developerRepository.existsById(999L)).thenReturn(false);
        assertThrows(ResourceNotFoundException.class, () -> projectService.getProjectsByDeveloperId(999L));
    }

    @Test
    void getProjectsByDeveloperId_returnsMatchingProjects() {
        when(developerRepository.existsById(2L)).thenReturn(true);
        when(projectRepository.findProjectsByDeveloperId(2L)).thenReturn(List.of(existingProject));

        List<ProjectResponseDTO> projects = projectService.getProjectsByDeveloperId(2L);
        assertEquals(1, projects.size());
        assertEquals("DevConnect", projects.get(0).getProjectTitle());
    }

    @Test
    void replaceProject_reconcilesMembersInPlace() {
        UpdateProjectRequestDTO request = new UpdateProjectRequestDTO();
        request.setProjectTitle("DevConnect v2");
        request.setDescription("Updated description");
        request.setOwnerId(1L);
        request.setGithubUrl(null);
        request.setTechStackSkillIds(List.of());
        request.setMembers(List.of(new ProjectMemberRequestDTO(2L, ProjectMemberRole.ADMIN)));

        when(projectRepository.findById(100L)).thenReturn(Optional.of(existingProject));
        when(developerRepository.findById(1L)).thenReturn(Optional.of(owner));
        when(projectRepository.existsByProjectTitleIgnoreCaseAndOwnerDeveloperIdAndProjectIdNot(
                "DevConnect v2", 1L, 100L)).thenReturn(false);
        when(skillService.resolveSkillsByIds(List.of())).thenReturn(List.of());
        when(projectRepository.save(any(Project.class))).thenAnswer(inv -> inv.getArgument(0));

        ProjectResponseDTO response = projectService.replaceProject(100L, request);

        assertEquals("DevConnect v2", response.getProjectTitle());
        assertNull(response.getGithubUrl());
        assertTrue(response.getTechStack().isEmpty());
        assertEquals(1, response.getMembers().size());
        assertEquals(ProjectMemberRole.ADMIN, response.getMembers().get(0).getRole());
    }

    @Test
    void updateProject_patchLeavesOmittedFieldsUnchanged() {
        PatchProjectRequestDTO request = new PatchProjectRequestDTO();
        request.setDescription("Patched description");

        when(projectRepository.findById(100L)).thenReturn(Optional.of(existingProject));
        when(projectRepository.save(any(Project.class))).thenAnswer(inv -> inv.getArgument(0));

        ProjectResponseDTO response = projectService.updateProject(100L, request);

        assertEquals("DevConnect", response.getProjectTitle());
        assertEquals("Patched description", response.getDescription());
        assertEquals("https://github.com/alice/devconnect", response.getGithubUrl());
        assertEquals(List.of("Java"), response.getTechStack());
        assertEquals(1, response.getMembers().size());
    }
}
