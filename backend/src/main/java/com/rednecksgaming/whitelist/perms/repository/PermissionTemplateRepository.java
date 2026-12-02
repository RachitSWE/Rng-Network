// Written By: RachitSWE
// LICENSE: All rights reserved
// Year: 2026
package com.rednecksgaming.whitelist.perms.repository;

import com.rednecksgaming.whitelist.perms.domain.PermissionTemplate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Spring Data JPA repository for {@link PermissionTemplate}.
 */
@Repository
public interface PermissionTemplateRepository extends JpaRepository<PermissionTemplate, String> {

    List<PermissionTemplate> findAllByOrderByDisplayOrderAscNameAsc();
}
