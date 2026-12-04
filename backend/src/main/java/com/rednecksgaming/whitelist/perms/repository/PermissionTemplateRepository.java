// Written By: RachitSWE
// LICENSE: All rights reserved
// Year: 2026
package com.rednecksgaming.whitelist.perms.repository;

import com.rednecksgaming.whitelist.perms.domain.PermissionTemplate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Spring Data JPA repository for {@link PermissionTemplate}.
 */
@Repository
public interface PermissionTemplateRepository extends JpaRepository<PermissionTemplate, String> {

    List<PermissionTemplate> findAllByOrderByDisplayOrderAscNameAsc();

    Optional<PermissionTemplate> findByTemplateIdIgnoreCase(String templateId);

    boolean existsByTemplateIdIgnoreCase(String templateId);

    boolean existsByNameIgnoreCase(String name);

    boolean existsByFileNameIgnoreCase(String fileName);

    boolean existsByNameIgnoreCaseAndTemplateIdNotIgnoreCase(String name, String templateId);

    boolean existsByFileNameIgnoreCaseAndTemplateIdNotIgnoreCase(String fileName, String templateId);

    @Query("SELECT COALESCE(MAX(t.displayOrder), 0) FROM PermissionTemplate t")
    int findMaxDisplayOrder();
}
