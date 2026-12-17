package com.devconnect.DevConnect.service.Impl;

import com.devconnect.DevConnect.dto.developer.CreateDeveloperRequestDTO;
import com.devconnect.DevConnect.dto.developer.DeveloperResponseDTO;
import com.devconnect.DevConnect.dto.developer.PatchDeveloperRequestDTO;
import com.devconnect.DevConnect.dto.developer.UpdateDeveloperRequestDTO;
import com.devconnect.DevConnect.exception.DuplicateResourceException;
import com.devconnect.DevConnect.exception.ResourceNotFoundException;
import com.devconnect.DevConnect.model.Developer;
import com.devconnect.DevConnect.model.Skill;
import com.devconnect.DevConnect.repository.DeveloperRepository;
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
class DeveloperServiceImplTest {

    @Mock
    private DeveloperRepository developerRepository;

    @Mock
    private SkillService skillService;

    @InjectMocks
    private DeveloperServiceImpl developerService;

    private Developer existingDeveloper;
    private Skill javaSkill;
    private Skill springSkill;

    @BeforeEach
    void setUp() {
        javaSkill = new Skill("Java", "Language");
        javaSkill.setId(1L);
        springSkill = new Skill("Spring Boot", "Framework");
        springSkill.setId(2L);

        existingDeveloper = new Developer("Alice", "alice@example.com", "+919876543210");
        existingDeveloper.setDeveloperId(10L);
        existingDeveloper.setBio("Backend engineer");
        existingDeveloper.setGitHubURL("https://github.com/alice");
        existingDeveloper.setLinkedInURL("https://linkedin.com/in/alice");
        existingDeveloper.setYearsOfExperience(3.5);
        existingDeveloper.setSkills(List.of(javaSkill));
    }

    @Test
    void createDeveloper_success() {
        CreateDeveloperRequestDTO request = new CreateDeveloperRequestDTO();
        request.setName("Alice");
        request.setEmail("alice@example.com");
        request.setPhoneNumber("+919876543210");
        request.setBio("Backend engineer");
        request.setGithubUrl("https://github.com/alice");
        request.setLinkedInUrl("https://linkedin.com/in/alice");
        request.setYearsOfExperience(3.5);
        request.setSkillIds(List.of(1L));

        when(developerRepository.existsByEmailOrPhoneNumber("alice@example.com", "+919876543210"))
                .thenReturn(false);
        when(skillService.resolveSkillsByIds(List.of(1L))).thenReturn(List.of(javaSkill));
        when(developerRepository.save(any(Developer.class))).thenReturn(existingDeveloper);

        DeveloperResponseDTO response = developerService.createDeveloper(request);

        assertEquals(10L, response.getId());
        assertEquals("Alice", response.getName());
        assertEquals(3.5, response.getYearsOfExperience());
        assertEquals(List.of("Java"), response.getSkills());
        assertEquals(0, response.getActiveProjectCount());
    }

    @Test
    void createDeveloper_duplicateThrowsConflict() {
        CreateDeveloperRequestDTO request = new CreateDeveloperRequestDTO();
        request.setEmail("alice@example.com");
        request.setPhoneNumber("+919876543210");

        when(developerRepository.existsByEmailOrPhoneNumber("alice@example.com", "+919876543210"))
                .thenReturn(true);

        assertThrows(DuplicateResourceException.class, () -> developerService.createDeveloper(request));
        verify(developerRepository, never()).save(any());
    }

    @Test
    void getDeveloperById_unknownThrowsNotFound() {
        when(developerRepository.findById(999L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> developerService.getDeveloperById(999L));
    }

    @Test
    void getDevelopersBySkill_filtersAndLimits() {
        when(developerRepository.getDeveloperBySkill("Java")).thenReturn(List.of(existingDeveloper));

        List<DeveloperResponseDTO> results = developerService.getDevelopersBySkill("Java", null, 5);
        assertEquals(1, results.size());
        assertEquals("Alice", results.get(0).getName());
    }

    @Test
    void replaceDeveloper_replacesAllFieldsAndClearsOptionalWhenNull() {
        UpdateDeveloperRequestDTO request = new UpdateDeveloperRequestDTO();
        request.setName("Alice Updated");
        request.setEmail("alice2@example.com");
        request.setPhoneNumber("+919876543211");
        request.setBio("Staff engineer");
        request.setGithubUrl(null);
        request.setLinkedInUrl(null);
        request.setYearsOfExperience(6.0);
        request.setSkillIds(List.of(2L));

        when(developerRepository.findById(10L)).thenReturn(Optional.of(existingDeveloper));
        when(developerRepository.existsByEmailAndDeveloperIdNot("alice2@example.com", 10L)).thenReturn(false);
        when(developerRepository.existsByPhoneNumberAndDeveloperIdNot("+919876543211", 10L)).thenReturn(false);
        when(skillService.resolveSkillsByIds(List.of(2L))).thenReturn(List.of(springSkill));
        when(developerRepository.save(any(Developer.class))).thenAnswer(inv -> inv.getArgument(0));

        DeveloperResponseDTO response = developerService.replaceDeveloper(10L, request);

        assertEquals(10L, response.getId());
        assertEquals("Alice Updated", response.getName());
        assertNull(response.getGithubUrl());
        assertNull(response.getLinkedinUrl());
        assertEquals(6.0, response.getYearsOfExperience());
        assertEquals(List.of("Spring Boot"), response.getSkills());
    }

    @Test
    void updateDeveloper_patchPreservesOmittedFields() {
        PatchDeveloperRequestDTO request = new PatchDeveloperRequestDTO();
        request.setBio("Updated bio only");

        when(developerRepository.findById(10L)).thenReturn(Optional.of(existingDeveloper));
        when(developerRepository.save(any(Developer.class))).thenAnswer(inv -> inv.getArgument(0));

        DeveloperResponseDTO response = developerService.updateDeveloper(10L, request);

        assertEquals("Alice", response.getName());
        assertEquals("alice@example.com", response.getEmail());
        assertEquals("Updated bio only", response.getBio());
        assertEquals("https://github.com/alice", response.getGithubUrl());
        assertEquals(3.5, response.getYearsOfExperience());
        assertEquals(List.of("Java"), response.getSkills());
    }
}
