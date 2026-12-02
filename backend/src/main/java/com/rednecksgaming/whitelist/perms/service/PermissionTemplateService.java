// Written By: RachitSWE
// LICENSE: All rights reserved
// Year: 2026
package com.rednecksgaming.whitelist.perms.service;

import com.rednecksgaming.server.domain.Server;
import com.rednecksgaming.server.repository.ServerRepository;
import com.rednecksgaming.whitelist.perms.domain.PermissionTemplate;
import com.rednecksgaming.whitelist.perms.domain.RolePermissions;
import com.rednecksgaming.whitelist.perms.dto.ApplyTemplateRequest;
import com.rednecksgaming.whitelist.perms.dto.ApplyTemplateResultDto;
import com.rednecksgaming.whitelist.perms.dto.ApplyTemplateTargetRoleDto;
import com.rednecksgaming.whitelist.perms.dto.PermissionTemplateDto;
import com.rednecksgaming.whitelist.perms.dto.UpdatePermissionTemplateRequest;
import com.rednecksgaming.whitelist.perms.event.RolePermissionsUpdatedEvent;
import com.rednecksgaming.whitelist.perms.mapper.PermissionTemplateMapper;
import com.rednecksgaming.whitelist.perms.repository.PermissionTemplateRepository;
import com.rednecksgaming.whitelist.perms.repository.RolePermissionsRepository;
import com.rednecksgaming.whitelist.roles.domain.MatrixDesignation;
import com.rednecksgaming.whitelist.roles.repository.MatrixDesignationRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Set;

/**
 * Manages persisted permission templates, eligible target resolution, and transactional bulk overwrites.
 */
@Service
public class PermissionTemplateService {

    private final PermissionTemplateRepository templateRepository;
    private final RolePermissionsRepository rolePermissionsRepository;
    private final MatrixDesignationRepository designationRepository;
    private final ServerRepository serverRepository;
    private final PermsSchemaNormalizer schemaNormalizer;
    private final PermissionTemplateMapper mapper;
    private final ApplicationEventPublisher eventPublisher;

    public PermissionTemplateService(
            PermissionTemplateRepository templateRepository,
            RolePermissionsRepository rolePermissionsRepository,
            MatrixDesignationRepository designationRepository,
            ServerRepository serverRepository,
            PermsSchemaNormalizer schemaNormalizer,
            PermissionTemplateMapper mapper,
            ApplicationEventPublisher eventPublisher
    ) {
        this.templateRepository = templateRepository;
        this.rolePermissionsRepository = rolePermissionsRepository;
        this.designationRepository = designationRepository;
        this.serverRepository = serverRepository;
        this.schemaNormalizer = schemaNormalizer;
        this.mapper = mapper;
        this.eventPublisher = eventPublisher;
    }

    /**
     * Lists all persisted permission templates ordered for explorer presentation.
     *
     * @return ordered list of {@link PermissionTemplateDto}
     */
    @Transactional(readOnly = true)
    public List<PermissionTemplateDto> getAllTemplates() {
        List<Server> servers = serverRepository.findAll();
        List<String> serverSlugs = extractServerSlugs(servers);
        Map<String, String> serverNames = loadServerNamesBySlug(servers);

        return templateRepository.findAllByOrderByDisplayOrderAscNameAsc().stream()
                .map(entity -> mapper.toDto(
                        entity,
                        schemaNormalizer.normalize(entity.getPermissions(), serverSlugs, resolveTemplateWeight(entity)),
                        serverNames
                ))
                .toList();
    }

    /**
     * Retrieves a single persisted template by ID.
     *
     * @param templateId template identifier
     * @return normalized {@link PermissionTemplateDto}
     */
    @Transactional(readOnly = true)
    public PermissionTemplateDto getTemplate(String templateId) {
        PermissionTemplate entity = loadTemplateOrThrow(templateId);
        List<Server> servers = serverRepository.findAll();
        List<String> serverSlugs = extractServerSlugs(servers);
        Map<String, String> serverNames = loadServerNamesBySlug(servers);
        Map<String, Object> normalized = schemaNormalizer.normalize(
                entity.getPermissions(),
                serverSlugs,
                resolveTemplateWeight(entity)
        );
        return mapper.toDto(entity, normalized, serverNames);
    }

    /**
     * Updates a permission template's JSONB tree with strict optimistic locking and ancestor sanitization.
     *
     * @param templateId    target template identifier
     * @param request       updated permissions payload and expected version
     * @param operatorEmail email of the operator executing the mutation
     * @return updated {@link PermissionTemplateDto}
     */
    @Transactional
    public PermissionTemplateDto updateTemplate(
            String templateId,
            UpdatePermissionTemplateRequest request,
            String operatorEmail
    ) {
        PermissionTemplate entity = loadTemplateOrThrow(templateId);
        if (!Objects.equals(request.version(), entity.getVersion())) {
            throw new OptimisticLockingFailureException(
                    "Version conflict updating permission template " + templateId
            );
        }

        List<Server> servers = serverRepository.findAll();
        List<String> serverSlugs = extractServerSlugs(servers);
        Map<String, Object> sanitized = schemaNormalizer.normalize(
                request.permissions(),
                serverSlugs,
                resolveTemplateWeight(entity)
        );

        entity.setPermissions(sanitized);
        entity.setUpdatedBy(operatorEmail);

        PermissionTemplate saved = templateRepository.saveAndFlush(entity);
        return mapper.toDto(saved, saved.getPermissions(), loadServerNamesBySlug(servers));
    }

    /**
     * Resolves all explicit {@link RolePermissions} records eligible to be overwritten by {@code templateId}.
     *
     * @param templateId target template identifier
     * @return ordered list of matched {@link ApplyTemplateTargetRoleDto}
     */
    @Transactional(readOnly = true)
    public List<ApplyTemplateTargetRoleDto> getApplyTargets(String templateId) {
        PermissionTemplate template = loadTemplateOrThrow(templateId);
        Map<String, MatrixDesignation> designationsById = loadDesignationsById();
        Map<String, String> designationNames = extractDesignationNames(designationsById);

        return resolveOrderedEligibleRoles(template, designationsById).stream()
                .map(rp -> mapper.toTargetRoleDto(rp, designationNames))
                .toList();
    }

    /**
     * Overwrites every confirmed target role's permissions with the template's normalized schema inside one transaction.
     *
     * @param templateId    source template identifier
     * @param request       confirmed target role identifiers
     * @param operatorEmail email of the operator executing the bulk apply
     * @return {@link ApplyTemplateResultDto} summarizing the applied roles
     */
    @Transactional
    public ApplyTemplateResultDto applyTemplate(
            String templateId,
            ApplyTemplateRequest request,
            String operatorEmail
    ) 
    {
        PermissionTemplate template = loadTemplateOrThrow(templateId);
        Set<String> requestedIds = deduplicateTargetIds(request);
        if (requestedIds.isEmpty()) {
            throw new IllegalArgumentException("At least one target role ID is required");
        }

        Map<String, MatrixDesignation> designationsById = loadDesignationsById();
        Map<String, RolePermissions> eligibleById = new LinkedHashMap<>();
        for (RolePermissions rp : resolveOrderedEligibleRoles(template, designationsById)) {
            eligibleById.put(rp.getRoleId(), rp);
        }

        List<RolePermissions> targetsToUpdate = new ArrayList<>(requestedIds.size());
        for (String requestedId : requestedIds) {
            RolePermissions target = eligibleById.get(requestedId);
            if (target == null) {
                throw new IllegalArgumentException(
                        "Role is not eligible for template " + templateId + ": " + requestedId
                );
            }
            targetsToUpdate.add(target);
        }

        List<String> serverSlugs = extractServerSlugs(serverRepository.findAll());
        for (RolePermissions target : targetsToUpdate) {
            int targetWeight = target.getRankWeight() != null ? target.getRankWeight() : 0;
            Map<String, Object> sanitizedCopy = schemaNormalizer.normalize(
                    template.getPermissions(),
                    serverSlugs,
                    targetWeight
            );
            target.setPermissions(sanitizedCopy);
            target.setUpdatedBy(operatorEmail);
        }

        List<RolePermissions> savedRoles = rolePermissionsRepository.saveAllAndFlush(targetsToUpdate);
        Instant now = Instant.now();
        List<String> updatedRoleIds = new ArrayList<>(savedRoles.size());
        for (RolePermissions saved : savedRoles) {
            updatedRoleIds.add(saved.getRoleId());
            eventPublisher.publishEvent(new RolePermissionsUpdatedEvent(saved.getRoleId(), operatorEmail, now));
        }

        return new ApplyTemplateResultDto(
                template.getTemplateId(),
                template.getName(),
                updatedRoleIds.size(),
                updatedRoleIds
        );
    }

    private PermissionTemplate loadTemplateOrThrow(String templateId) {
        return templateRepository.findById(templateId)
                .orElseThrow(() -> new NoSuchElementException("Permission template not found: " + templateId));
    }

    private List<RolePermissions> resolveOrderedEligibleRoles(
            PermissionTemplate template,
            Map<String, MatrixDesignation> designationsById
    ) {
        int minWeight = template.getMinRankWeight() != null ? template.getMinRankWeight() : 0;
        int maxWeight = template.getMaxRankWeight() != null ? template.getMaxRankWeight() : minWeight;
        Set<String> excludedDesignations = template.parseExcludedDesignationSet();

        Comparator<RolePermissions> order = Comparator
                .comparingInt((RolePermissions rp) -> {
                    MatrixDesignation md = designationsById.get(rp.getDesignationId());
                    return md != null && md.getPosition() != null ? md.getPosition() : Integer.MAX_VALUE;
                })
                .thenComparing(rp -> rp.getRankWeight() != null ? rp.getRankWeight() : 0, Comparator.reverseOrder())
                .thenComparing(rp -> rp.getRoleName() != null ? rp.getRoleName() : "");

        return rolePermissionsRepository
                .findByRankWeightBetweenOrderByRankWeightDescRoleIdAsc(minWeight, maxWeight)
                .stream()
                .filter(rp -> rp.getDesignationId() == null || !excludedDesignations.contains(rp.getDesignationId()))
                .sorted(order)
                .toList();
    }

    private Set<String> deduplicateTargetIds(ApplyTemplateRequest request) {
        Set<String> uniqueIds = new LinkedHashSet<>();
        if (request == null || request.targetRoleIds() == null) {
            return uniqueIds;
        }
        for (String id : request.targetRoleIds()) {
            if (id != null && !id.isBlank()) {
                uniqueIds.add(id.trim());
            }
        }
        return uniqueIds;
    }

    private int resolveTemplateWeight(PermissionTemplate entity) {
        return entity.getMaxRankWeight() != null ? entity.getMaxRankWeight() : 0;
    }

    private Map<String, MatrixDesignation> loadDesignationsById() {
        Map<String, MatrixDesignation> map = new LinkedHashMap<>();
        for (MatrixDesignation md : designationRepository.findAllByOrderByPositionAsc()) {
            map.put(md.getId(), md);
        }
        return map;
    }

    private Map<String, String> extractDesignationNames(Map<String, MatrixDesignation> designationsById) {
        Map<String, String> map = new LinkedHashMap<>();
        for (Map.Entry<String, MatrixDesignation> entry : designationsById.entrySet()) {
            map.put(entry.getKey(), entry.getValue().getName());
        }
        return map;
    }

    private List<String> extractServerSlugs(List<Server> servers) {
        return servers.stream().map(Server::getSlug).toList();
    }

    private Map<String, String> loadServerNamesBySlug(List<Server> servers) {
        Map<String, String> map = new LinkedHashMap<>();
        for (Server server : servers) {
            if (server.getSlug() != null && server.getName() != null) {
                map.put(server.getSlug(), server.getName());
            }
        }
        return map;
    }
}
