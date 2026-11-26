package com.skillup.backend.service;

import com.skillup.backend.exception.ApiException;
import com.skillup.backend.model.Skill;
import com.skillup.backend.repository.SkillRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Référentiel unique des compétences (offres, candidats, ATS, passeport). */
@Service
public class SkillService {

    private final SkillRepository repository;

    public SkillService(SkillRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public List<Skill> all() {
        return repository.findAllByOrderByNameAsc();
    }

    /** Convertit des noms en compétences, en créant celles qui n'existent pas encore. */
    @Transactional
    public Set<Skill> resolve(Collection<String> names) {
        Set<Skill> result = new LinkedHashSet<>();
        if (names == null) return result;
        for (String raw : names) {
            if (raw == null) continue;
            if (raw.isBlank()) continue;
            String name = com.skillup.backend.validation.Validators.skillName(raw);
            Skill skill = repository.findByNameIgnoreCase(name).orElseGet(() -> {
                Skill s = new Skill();
                s.setName(name);
                s.setCategory("OTHER");
                return repository.save(s);
            });
            result.add(skill);
        }
        if (result.size() > 40) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "40 compétences maximum.");
        }
        return result;
    }
}
