// Written By: RachitSWE
// LICENSE: All rights reserved
// Year: 2026
package com.rednecksgaming.whitelist.perms.repository;

import com.rednecksgaming.whitelist.perms.domain.PermissionTemplate;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class PermissionTemplateRepositoryTest {

    @Autowired
    private PermissionTemplateRepository templateRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    @DisplayName("Flyway V12 seeds the 4 canonical permission templates with nested whitelist schema")
    void shouldSeedFourCanonicalTemplatesViaFlyway() {
        List<PermissionTemplate> templates = templateRepository.findAllByOrderByDisplayOrderAscNameAsc();

        assertThat(templates)
                .extracting(PermissionTemplate::getTemplateId)
                .containsExactly("tpl_executive_director", "tpl_minister", "tpl_secretary", "tpl_staff");

        PermissionTemplate minister = templates.stream()
                .filter(t -> "tpl_minister".equals(t.getTemplateId()))
                .findFirst()
                .orElseThrow();
        assertThat(minister.parseExcludedDesignationSet())
                .containsExactly("des_supreme", "des_chancellory");
        assertThat(minister.getPermissions())
                .containsKeys("dashboard", "dashboard.servers", "dashboard.whitelist", "dashboard.account");
    }

    @Test
    @DisplayName("Enforces @Version optimistic locking when updating a persisted template")
    void shouldEnforceOptimisticLocking() {
        PermissionTemplate original = templateRepository.findById("tpl_staff").orElseThrow();
        Long staleVersion = original.getVersion();

        Map<String, Object> updatedPerms = new LinkedHashMap<>(original.getPermissions());
        updatedPerms.put("dashboard", Map.of("enabled", true));
        original.setPermissions(updatedPerms);
        templateRepository.saveAndFlush(original);

        entityManager.detach(original);
        PermissionTemplate staleAttempt = new PermissionTemplate(
                original.getTemplateId(),
                original.getName(),
                original.getFileName(),
                original.getRankCode(),
                original.getMinRankWeight(),
                original.getMaxRankWeight(),
                original.getExcludedDesignations(),
                original.getDisplayOrder(),
                Map.of("dashboard", Map.of("enabled", false)),
                "stale-operator"
        );
        staleAttempt.setVersion(staleVersion);

        assertThatThrownBy(() -> templateRepository.saveAndFlush(staleAttempt))
                .isInstanceOf(OptimisticLockingFailureException.class);
    }

    @Test
    @DisplayName("Supports case-insensitive existence queries, max displayOrder, and unique constraint checks")
    void shouldEnforceUniquenessAndQueryMetadata() {
        assertThat(templateRepository.findByTemplateIdIgnoreCase("TPL_MINISTER")).isPresent();
        assertThat(templateRepository.findByTemplateIdIgnoreCase("tpl_nonexistent")).isEmpty();
        assertThat(templateRepository.existsByTemplateIdIgnoreCase("TPL_MINISTER")).isTrue();
        assertThat(templateRepository.existsByNameIgnoreCase("minister profile")).isTrue();
        assertThat(templateRepository.existsByFileNameIgnoreCase("MINISTER_PROFILE.JSON")).isTrue();
        assertThat(templateRepository.existsByNameIgnoreCaseAndTemplateIdNotIgnoreCase("minister profile", "TPL_MINISTER")).isFalse();
        assertThat(templateRepository.existsByNameIgnoreCaseAndTemplateIdNotIgnoreCase("minister profile", "tpl_staff")).isTrue();
        assertThat(templateRepository.existsByFileNameIgnoreCaseAndTemplateIdNotIgnoreCase("MINISTER_PROFILE.JSON", "TPL_MINISTER")).isFalse();
        assertThat(templateRepository.existsByFileNameIgnoreCaseAndTemplateIdNotIgnoreCase("MINISTER_PROFILE.JSON", "tpl_staff")).isTrue();
        assertThat(templateRepository.existsByTemplateIdIgnoreCase("tpl_nonexistent")).isFalse();
        assertThat(templateRepository.findMaxDisplayOrder()).isGreaterThanOrEqualTo(4);

        PermissionTemplate duplicateName = new PermissionTemplate(
                "tpl_unique_id",
                "Minister Profile",
                "unique_profile.json",
                "R5",
                5,
                5,
                "",
                5,
                Map.of("dashboard", Map.of("enabled", false)),
                "chief@rng.gg"
        );
        assertThatThrownBy(() -> templateRepository.saveAndFlush(duplicateName))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
