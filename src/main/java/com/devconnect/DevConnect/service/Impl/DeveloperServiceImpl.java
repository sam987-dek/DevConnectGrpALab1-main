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
import com.devconnect.DevConnect.service.DeveloperService;
import com.devconnect.DevConnect.service.SkillService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class DeveloperServiceImpl implements DeveloperService {

    private final DeveloperRepository developerRepository;
    private final SkillService skillService;

    public DeveloperServiceImpl(DeveloperRepository developerRepository, SkillService skillService) {
        this.developerRepository = developerRepository;
        this.skillService = skillService;
    }

    @Override
    @Transactional(readOnly = true)
    public List<DeveloperResponseDTO> getAllDevelopers() {
        return developerRepository.findAll()
                .stream()
                .map(DeveloperResponseDTO::from)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public DeveloperResponseDTO getDeveloperById(Long developerId) {
        Developer developer = findDeveloperOrThrow(developerId);
        return DeveloperResponseDTO.from(developer);
    }

    @Override
    @Transactional(readOnly = true)
    public List<DeveloperResponseDTO> getDevelopersBySkill(String skill, String name, int count) {
        List<Developer> matched;
        if (name != null && !name.isBlank()) {
            matched = developerRepository.getDeveloperBySkillAndName(skill, name.trim());
        } else {
            matched = developerRepository.getDeveloperBySkill(skill);
        }

        var stream = matched.stream();
        if (count > 0) {
            stream = stream.limit(count);
        }
        return stream.map(DeveloperResponseDTO::from).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public DeveloperResponseDTO createDeveloper(CreateDeveloperRequestDTO dto) {
        if (developerRepository.existsByEmailOrPhoneNumber(dto.getEmail(), dto.getPhoneNumber())) {
            throw new DuplicateResourceException("Developer with the same email or phone number already exists");
        }

        List<Skill> skills = skillService.resolveSkillsByIds(dto.getSkillIds());

        Developer newDeveloper = new Developer();
        newDeveloper.setName(dto.getName());
        newDeveloper.setEmail(dto.getEmail());
        newDeveloper.setPhoneNumber(dto.getPhoneNumber());
        newDeveloper.setBio(dto.getBio());
        newDeveloper.setLinkedInURL(dto.getLinkedInUrl());
        newDeveloper.setGitHubURL(dto.getGithubUrl());
        newDeveloper.setYearsOfExperience(dto.getYearsOfExperience());
        newDeveloper.setSkills(skills);

        Developer savedDeveloper = developerRepository.save(newDeveloper);
        return DeveloperResponseDTO.from(savedDeveloper);
    }

    @Override
    @Transactional
    public DeveloperResponseDTO replaceDeveloper(Long developerId, UpdateDeveloperRequestDTO dto) {
        Developer existing = findDeveloperOrThrow(developerId);

        validateUniqueContactForUpdate(developerId, dto.getEmail(), dto.getPhoneNumber());

        List<Skill> skills = skillService.resolveSkillsByIds(dto.getSkillIds());

        existing.setName(dto.getName());
        existing.setEmail(dto.getEmail());
        existing.setPhoneNumber(dto.getPhoneNumber());
        existing.setBio(dto.getBio());
        existing.setGitHubURL(dto.getGithubUrl());
        existing.setLinkedInURL(dto.getLinkedInUrl());
        existing.setYearsOfExperience(dto.getYearsOfExperience());
        existing.setSkills(skills);

        Developer saved = developerRepository.save(existing);
        return DeveloperResponseDTO.from(saved);
    }

    @Override
    @Transactional
    public DeveloperResponseDTO updateDeveloper(Long developerId, PatchDeveloperRequestDTO dto) {
        Developer existing = findDeveloperOrThrow(developerId);

        if (dto.getEmail() != null && !dto.getEmail().equals(existing.getEmail())) {
            validateUniqueEmailForUpdate(developerId, dto.getEmail());
            existing.setEmail(dto.getEmail());
        }
        if (dto.getPhoneNumber() != null && !dto.getPhoneNumber().equals(existing.getPhoneNumber())) {
            validateUniquePhoneForUpdate(developerId, dto.getPhoneNumber());
            existing.setPhoneNumber(dto.getPhoneNumber());
        }
        if (dto.getName() != null) {
            existing.setName(dto.getName());
        }
        if (dto.getBio() != null) {
            existing.setBio(dto.getBio());
        }
        if (dto.getGithubUrl() != null) {
            existing.setGitHubURL(dto.getGithubUrl());
        }
        if (dto.getLinkedInUrl() != null) {
            existing.setLinkedInURL(dto.getLinkedInUrl());
        }
        if (dto.getYearsOfExperience() != null) {
            existing.setYearsOfExperience(dto.getYearsOfExperience());
        }
        if (dto.getSkillIds() != null) {
            List<Skill> skills = skillService.resolveSkillsByIds(dto.getSkillIds());
            existing.setSkills(skills);
        }

        Developer saved = developerRepository.save(existing);
        return DeveloperResponseDTO.from(saved);
    }

    private Developer findDeveloperOrThrow(Long developerId) {
        return developerRepository.findById(developerId)
                .orElseThrow(() -> new ResourceNotFoundException("Developer", "id", developerId));
    }

    private void validateUniqueContactForUpdate(Long developerId, String email, String phoneNumber) {
        validateUniqueEmailForUpdate(developerId, email);
        validateUniquePhoneForUpdate(developerId, phoneNumber);
    }

    private void validateUniqueEmailForUpdate(Long developerId, String email) {
        if (developerRepository.existsByEmailAndDeveloperIdNot(email, developerId)) {
            throw new DuplicateResourceException("Another developer already uses email: " + email);
        }
    }

    private void validateUniquePhoneForUpdate(Long developerId, String phoneNumber) {
        if (developerRepository.existsByPhoneNumberAndDeveloperIdNot(phoneNumber, developerId)) {
            throw new DuplicateResourceException("Another developer already uses phone number: " + phoneNumber);
        }
    }
}
