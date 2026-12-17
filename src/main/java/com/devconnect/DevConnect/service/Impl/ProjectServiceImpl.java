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
import com.devconnect.DevConnect.model.Skill;
import com.devconnect.DevConnect.repository.DeveloperRepository;
import com.devconnect.DevConnect.repository.ProjectRepository;
import com.devconnect.DevConnect.service.ProjectService;
import com.devconnect.DevConnect.service.SkillService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class ProjectServiceImpl implements ProjectService {

    private final ProjectRepository projectRepository;
    private final DeveloperRepository developerRepository;
    private final SkillService skillService;

    public ProjectServiceImpl(
            ProjectRepository projectRepository,
            DeveloperRepository developerRepository,
            SkillService skillService
    ) {
        this.projectRepository = projectRepository;
        this.developerRepository = developerRepository;
        this.skillService = skillService;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProjectResponseDTO> getAllProjects() {
        return projectRepository.findAll()
                .stream()
                .map(ProjectResponseDTO::from)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public ProjectResponseDTO getProjectById(Long id) {
        Project project = findProjectOrThrow(id);
        return ProjectResponseDTO.from(project);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProjectResponseDTO> getProjectsBySkill(String skill) {
        return projectRepository.findProjectsBySkill(skill)
                .stream()
                .map(ProjectResponseDTO::from)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProjectResponseDTO> getProjectsByDeveloperId(Long developerId) {
        if (!developerRepository.existsById(developerId)) {
            throw new ResourceNotFoundException("Developer", "id", developerId);
        }
        return projectRepository.findProjectsByDeveloperId(developerId)
                .stream()
                .map(ProjectResponseDTO::from)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public ProjectResponseDTO createProject(CreateProjectRequestDTO dto) {
        Developer owner = findDeveloperOrThrow(dto.getOwnerId());

        if (projectRepository.existsByProjectTitleIgnoreCaseAndOwnerDeveloperId(
                dto.getProjectTitle(), owner.getDeveloperId())) {
            throw new DuplicateResourceException(
                    "Project already exists with title '" + dto.getProjectTitle()
                            + "' for owner id " + owner.getDeveloperId());
        }

        List<Skill> techStack = skillService.resolveSkillsByIds(dto.getTechStackSkillIds());

        Project project = new Project();
        project.setProjectTitle(dto.getProjectTitle());
        project.setDescription(dto.getDescription());
        project.setGithubUrl(dto.getGithubUrl());
        project.setOwner(owner);
        project.setTechStack(techStack);

        if (dto.getMembers() != null) {
            reconcileMembers(project, dto.getMembers());
        }

        Project saved = projectRepository.save(project);
        return ProjectResponseDTO.from(saved);
    }

    @Override
    @Transactional
    public ProjectResponseDTO replaceProject(Long id, UpdateProjectRequestDTO dto) {
        Project existing = findProjectOrThrow(id);
        Developer owner = findDeveloperOrThrow(dto.getOwnerId());

        if (projectRepository.existsByProjectTitleIgnoreCaseAndOwnerDeveloperIdAndProjectIdNot(
                dto.getProjectTitle(), owner.getDeveloperId(), id)) {
            throw new DuplicateResourceException(
                    "Another project already exists with title '" + dto.getProjectTitle()
                            + "' for owner id " + owner.getDeveloperId());
        }

        List<Skill> techStack = skillService.resolveSkillsByIds(dto.getTechStackSkillIds());

        existing.setProjectTitle(dto.getProjectTitle());
        existing.setDescription(dto.getDescription());
        existing.setGithubUrl(dto.getGithubUrl());
        existing.setOwner(owner);
        existing.setTechStack(techStack);

        reconcileMembers(existing, dto.getMembers() != null ? dto.getMembers() : List.of());

        Project saved = projectRepository.save(existing);
        return ProjectResponseDTO.from(saved);
    }

    @Override
    @Transactional
    public ProjectResponseDTO updateProject(Long id, PatchProjectRequestDTO dto) {
        Project existing = findProjectOrThrow(id);

        String targetTitle = dto.getProjectTitle() != null ? dto.getProjectTitle() : existing.getProjectTitle();
        Developer targetOwner = dto.getOwnerId() != null ? findDeveloperOrThrow(dto.getOwnerId()) : existing.getOwner();

        boolean titleOrOwnerChanged = dto.getProjectTitle() != null || dto.getOwnerId() != null;
        if (titleOrOwnerChanged && projectRepository.existsByProjectTitleIgnoreCaseAndOwnerDeveloperIdAndProjectIdNot(
                targetTitle, targetOwner.getDeveloperId(), id)) {
            throw new DuplicateResourceException(
                    "Another project already exists with title '" + targetTitle
                            + "' for owner id " + targetOwner.getDeveloperId());
        }

        if (dto.getProjectTitle() != null) {
            existing.setProjectTitle(dto.getProjectTitle());
        }
        if (dto.getDescription() != null) {
            existing.setDescription(dto.getDescription());
        }
        if (dto.getGithubUrl() != null) {
            existing.setGithubUrl(dto.getGithubUrl());
        }
        if (dto.getOwnerId() != null) {
            existing.setOwner(targetOwner);
        }
        if (dto.getTechStackSkillIds() != null) {
            List<Skill> techStack = skillService.resolveSkillsByIds(dto.getTechStackSkillIds());
            existing.setTechStack(techStack);
        }
        if (dto.getMembers() != null) {
            reconcileMembers(existing, dto.getMembers());
        }

        Project saved = projectRepository.save(existing);
        return ProjectResponseDTO.from(saved);
    }

    /**
     * Reconciles project members in place so existing (developer_id, project_id) rows
     * update their role without triggering unique-constraint collisions on insert/delete order.
     */
    private void reconcileMembers(Project project, List<ProjectMemberRequestDTO> requestedMembers) {
        Set<Long> seenDeveloperIds = new HashSet<>();
        for (ProjectMemberRequestDTO memberReq : requestedMembers) {
            if (!seenDeveloperIds.add(memberReq.getDeveloperId())) {
                throw new DuplicateResourceException(
                        "Duplicate member developerId in request: " + memberReq.getDeveloperId());
            }
        }

        List<ProjectMember> currentMembers = project.getMembers();
        if (currentMembers == null) {
            currentMembers = new ArrayList<>();
        }

        Map<Long, ProjectMember> existingByDevId = new HashMap<>();
        for (ProjectMember existingMember : currentMembers) {
            if (existingMember.getDeveloper() != null) {
                existingByDevId.put(existingMember.getDeveloper().getDeveloperId(), existingMember);
            }
        }

        currentMembers.removeIf(member ->
                member.getDeveloper() == null || !seenDeveloperIds.contains(member.getDeveloper().getDeveloperId()));

        for (ProjectMemberRequestDTO memberReq : requestedMembers) {
            ProjectMember existingMember = existingByDevId.get(memberReq.getDeveloperId());
            if (existingMember != null) {
                existingMember.setRole(memberReq.getRole());
            } else {
                Developer memberDeveloper = findDeveloperOrThrow(memberReq.getDeveloperId());
                currentMembers.add(new ProjectMember(memberDeveloper, project, memberReq.getRole()));
            }
        }
    }

    private Project findProjectOrThrow(Long projectId) {
        return projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project", "id", projectId));
    }

    private Developer findDeveloperOrThrow(Long developerId) {
        return developerRepository.findById(developerId)
                .orElseThrow(() -> new ResourceNotFoundException("Developer", "id", developerId));
    }
}
