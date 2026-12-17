package com.devconnect.DevConnect.service.Impl;

import com.devconnect.DevConnect.dto.skill.CreateSkillRequestDTO;
import com.devconnect.DevConnect.dto.skill.SkillResponseDTO;
import com.devconnect.DevConnect.exception.DuplicateResourceException;
import com.devconnect.DevConnect.exception.ResourceNotFoundException;
import com.devconnect.DevConnect.model.Skill;
import com.devconnect.DevConnect.repository.SkillRepository;
import com.devconnect.DevConnect.service.SkillService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class SkillServiceImpl implements SkillService {

    private final SkillRepository skillRepository;

    public SkillServiceImpl(SkillRepository skillRepository) {
        this.skillRepository = skillRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<SkillResponseDTO> getAllSkills() {
        return skillRepository.findAll()
                .stream()
                .map(SkillResponseDTO::from)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public SkillResponseDTO createSkill(CreateSkillRequestDTO request) {
        String trimmedName = request.getName().trim();
        if (skillRepository.existsByNameIgnoreCase(trimmedName)) {
            throw new DuplicateResourceException("Skill already exists with name: " + trimmedName);
        }
        Skill skill = new Skill(trimmedName, request.getCategory().trim());
        return SkillResponseDTO.from(skillRepository.save(skill));
    }

    @Override
    @Transactional(readOnly = true)
    public List<Skill> resolveSkillsByIds(List<Long> skillIds) {
        if (skillIds == null || skillIds.isEmpty()) {
            return new ArrayList<>();
        }

        // Preserve insertion order while deduplicating IDs
        Set<Long> uniqueIds = new LinkedHashSet<>(skillIds);
        Map<Long, Skill> foundById = skillRepository.findAllById(uniqueIds)
                .stream()
                .collect(Collectors.toMap(Skill::getId, Function.identity()));

        List<Skill> resolved = new ArrayList<>(uniqueIds.size());
        for (Long skillId : uniqueIds) {
            Skill skill = foundById.get(skillId);
            if (skill == null) {
                throw new ResourceNotFoundException("Skill", "id", skillId);
            }
            resolved.add(skill);
        }
        return resolved;
    }
}
