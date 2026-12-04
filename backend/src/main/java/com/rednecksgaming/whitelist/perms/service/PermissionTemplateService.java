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
import com.rednecksgaming.whitelist.perms.dto.CreatePermissionTemplateRequest;
import com.rednecksgaming.whitelist.perms.dto.PermissionTemplateConstraints;
import com.rednecksgaming.whitelist.perms.dto.PermissionTemplateDto;
import com.rednecksgaming.whitelist.perms.dto.UpdatePermissionTemplateMetadataRequest;
import com.rednecksgaming.whitelist.perms.dto.UpdatePermissionTemplateRequest;
import com.rednecksgaming.whitelist.perms.event.RolePermissionsUpdatedEvent;
import com.rednecksgaming.whitelist.perms.exception.DuplicatePermissionTemplateException;
import com.rednecksgaming.whitelist.perms.mapper.PermissionTemplateMapper;
import com.rednecksgaming.whitelist.perms.repository.PermissionTemplateRepository;
import com.rednecksgaming.whitelist.perms.repository.RolePermissionsRepository;
import com.rednecksgaming.whitelist.roles.domain.MatrixDesignation;
import com.rednecksgaming.whitelist.roles.domain.MatrixRank;
import com.rednecksgaming.whitelist.roles.repository.MatrixDesignationRepository;
import com.rednecksgaming.whitelist.roles.repository.MatrixRankRepository;
import org.springframework.beans.factory.annotation.Autowired;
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
import java.util.Locale;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Set;

/**
 * Manages persisted permission templates, eligible target resolution, and transactional bulk overwrites.
 */
@Service
public class PermissionTemplateService {

    private static final int MAX_EXCLUDED_DESIGNATIONS_LENGTH = 500;
    private static final int MAX_RANK_CODE_LENGTH = 20;
    private static final Set<String> RESERVED_TEMPLATE_IDS = Set.of("__templates__", "targets");

    private final PermissionTemplateRepository templateRepository;
    private final RolePermissionsRepository rolePermissionsRepository;
    private final MatrixDesignationRepository designationRepository;
    private final ServerRepository serverRepository;
    private final PermsSchemaNormalizer schemaNormalizer;
    private final PermissionTemplateMapper mapper;
    private final ApplicationEventPublisher eventPublisher;
    private final MatrixRankRepository rankRepository;

    public PermissionTemplateService(
            PermissionTemplateRepository templateRepository,
            RolePermissionsRepository rolePermissionsRepository,
            MatrixDesignationRepository designationRepository,
            ServerRepository serverRepository,
            PermsSchemaNormalizer schemaNormalizer,
            PermissionTemplateMapper mapper,
            ApplicationEventPublisher eventPublisher
    ) {
        this(
                templateRepository,
                rolePermissionsRepository,
                designationRepository,
                serverRepository,
                schemaNormalizer,
                mapper,
                eventPublisher,
                null
        );
    }

    @Autowired
    public PermissionTemplateService(
            PermissionTemplateRepository templateRepository,
            RolePermissionsRepository rolePermissionsRepository,
            MatrixDesignationRepository designationRepository,
            ServerRepository serverRepository,
            PermsSchemaNormalizer schemaNormalizer,
            PermissionTemplateMapper mapper,
            ApplicationEventPublisher eventPublisher,
            MatrixRankRepository rankRepository
    ) {
        this.templateRepository = templateRepository;
        this.rolePermissionsRepository = rolePermissionsRepository;
        this.designationRepository = designationRepository;
        this.serverRepository = serverRepository;
        this.schemaNormalizer = schemaNormalizer;
        this.mapper = mapper;
        this.eventPublisher = eventPublisher;
        this.rankRepository = rankRepository;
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
     * Validates domain constraints, creates a new template initialized with all permissions disabled,
     * flushes the record immediately, and verifies persistence readback from the database.
     *
     * @param request       validated template metadata payload
     * @param operatorEmail auditing email of the operator executing creation
     * @return persisted {@link PermissionTemplateDto} ready for immediate UI editing
     */
    @Transactional
    public PermissionTemplateDto createTemplate(
            CreatePermissionTemplateRequest request,
            String operatorEmail
    ) {
        String templateId = request.templateId().trim().toLowerCase(Locale.ROOT);
        if (RESERVED_TEMPLATE_IDS.contains(templateId)) {
            throw new IllegalArgumentException("Template ID is reserved: " + templateId);
        }

        String name = validateTemplateName(request.name());
        String fileName = normalizeValidatedFileName(request.fileName());
        int minWeight = request.minRankWeight();
        int maxWeight = request.maxRankWeight();
        validateRankBounds(minWeight, maxWeight);

        String rankCode = resolveAndValidateRankCode(minWeight, maxWeight);
        String excludedCsv = validateAndJoinExcludedDesignations(request.excludedDesignations());
        assertTemplateUniqueness(templateId, name, fileName);

        List<Server> servers = serverRepository.findAll();
        Map<String, Object> defaultTree = schemaNormalizer.buildDefaultTree(false, extractServerSlugs(servers));
        Map<String, Object> sanitizedPerms = schemaNormalizer.sanitizeDisabledAncestors(defaultTree);

        int nextDisplayOrder = templateRepository.findMaxDisplayOrder() + 1;
        PermissionTemplate created = new PermissionTemplate(
                templateId,
                name,
                fileName,
                rankCode,
                minWeight,
                maxWeight,
                excludedCsv,
                nextDisplayOrder,
                sanitizedPerms,
                operatorEmail
        );

        PermissionTemplate saved = templateRepository.saveAndFlush(created);
        PermissionTemplate verified = templateRepository.findById(saved.getTemplateId())
                .orElseThrow(() -> new IllegalStateException(
                        "Persisted permission template could not be verified: " + saved.getTemplateId()
                ));

        return mapper.toDto(verified, verified.getPermissions(), loadServerNamesBySlug(servers));
    }

    /**
     * Updates a permission template's metadata (name, file name, rank bounds, exclusions) with
     * strict optimistic concurrency locking while preserving existing JSONB toggle configurations.
     *
     * @param templateId    target template identifier
     * @param request       validated metadata update payload and expected version
     * @param operatorEmail auditing email of the operator executing the update
     * @return updated {@link PermissionTemplateDto}
     */
    @Transactional
    public PermissionTemplateDto updateTemplateMetadata(
            String templateId,
            UpdatePermissionTemplateMetadataRequest request,
            String operatorEmail
    ) {
        PermissionTemplate entity = loadTemplateOrThrow(templateId);
        if (!Objects.equals(request.version(), entity.getVersion())) {
            throw new OptimisticLockingFailureException(
                    "Version conflict updating metadata for permission template " + entity.getTemplateId()
            );
        }

        String name = validateTemplateName(request.name());
        String fileName = normalizeValidatedFileName(request.fileName());
        int minWeight = request.minRankWeight();
        int maxWeight = request.maxRankWeight();
        validateRankBounds(minWeight, maxWeight);

        String rankCode = resolveAndValidateRankCode(minWeight, maxWeight);
        String excludedCsv = validateAndJoinExcludedDesignations(request.excludedDesignations());
        assertTemplateMetadataUniqueness(entity.getTemplateId(), name, fileName);

        entity.setName(name);
        entity.setFileName(fileName);
        entity.setMinRankWeight(minWeight);
        entity.setMaxRankWeight(maxWeight);
        entity.setRankCode(rankCode);
        entity.setExcludedDesignations(excludedCsv);
        entity.setUpdatedBy(operatorEmail);

        PermissionTemplate saved = templateRepository.saveAndFlush(entity);
        List<Server> servers = serverRepository.findAll();
        Map<String, Object> normalized = schemaNormalizer.normalize(
                saved.getPermissions(),
                extractServerSlugs(servers),
                resolveTemplateWeight(saved)
        );
        return mapper.toDto(saved, normalized, loadServerNamesBySlug(servers));
    }

    /**
     * Deletes a permission template while enforcing strict {@code @Version} optimistic concurrency locking
     * and verifying removal from persistence.
     *
     * @param templateId      target template identifier
     * @param expectedVersion expected {@code @Version} observed by the caller
     */
    @Transactional
    public void deleteTemplate(String templateId, Long expectedVersion) {
        if (expectedVersion == null) {
            throw new IllegalArgumentException("Version is required for optimistic concurrency control");
        }
        PermissionTemplate entity = loadTemplateOrThrow(templateId);
        if (!Objects.equals(expectedVersion, entity.getVersion())) {
            throw new OptimisticLockingFailureException(
                    "Version conflict deleting permission template " + entity.getTemplateId()
            );
        }

        String resolvedId = entity.getTemplateId();
        templateRepository.delete(entity);
        templateRepository.flush();
        if (templateRepository.findById(resolvedId).isPresent()
                || templateRepository.existsByTemplateIdIgnoreCase(resolvedId)) {
            throw new IllegalStateException("Deleted permission template still present: " + resolvedId);
        }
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
        String trimmed = templateId != null ? templateId.trim() : "";
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException("Template ID must not be blank");
        }
        String normalized = trimmed.toLowerCase(Locale.ROOT);
        return templateRepository.findById(normalized)
                .or(() -> templateRepository.findByTemplateIdIgnoreCase(trimmed))
                .orElseThrow(() -> new NoSuchElementException("Permission template not found: " + normalized));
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

    private String normalizeValidatedFileName(String rawFileName) {
        String fileName = rawFileName.trim();
        if (fileName.contains("..") || fileName.contains("/") || fileName.contains("\\")) {
            throw new IllegalArgumentException("File name contains invalid path characters");
        }
        String lower = fileName.toLowerCase(Locale.ROOT);
        if (!lower.endsWith(".json")) {
            throw new IllegalArgumentException("File name must end with .json");
        }
        String stem = fileName.substring(0, fileName.length() - 5).trim();
        if (stem.isEmpty()) {
            throw new IllegalArgumentException("File name must include a name before .json");
        }
        return stem + ".json";
    }

    private String resolveAndValidateRankCode(int minWeight, int maxWeight) {
        String minCode;
        String maxCode;
        if (rankRepository != null) {
            MatrixRank minRank = rankRepository.findById(minWeight)
                    .orElseThrow(() -> new IllegalArgumentException("Unknown minimum rank weight: " + minWeight));
            MatrixRank maxRank = minWeight == maxWeight
                    ? minRank
                    : rankRepository.findById(maxWeight)
                            .orElseThrow(() -> new IllegalArgumentException("Unknown maximum rank weight: " + maxWeight));
            minCode = minRank.getCode();
            maxCode = maxRank.getCode();
        } else {
            minCode = "R" + minWeight;
            maxCode = "R" + maxWeight;
        }

        String rankCode = minWeight == maxWeight ? minCode : minCode + "-" + maxCode;
        if (rankCode.length() > MAX_RANK_CODE_LENGTH) {
            throw new IllegalArgumentException("Derived rank code exceeds 20 characters: " + rankCode);
        }
        return rankCode;
    }

    private String validateAndJoinExcludedDesignations(List<String> excludedDesignations) {
        if (excludedDesignations == null || excludedDesignations.isEmpty()) {
            return "";
        }
        Map<String, MatrixDesignation> validDesignations = loadDesignationsById();
        Set<String> cleaned = new LinkedHashSet<>();
        for (String rawId : excludedDesignations) {
            if (rawId == null || rawId.isBlank()) {
                continue;
            }
            String trimmed = rawId.trim();
            if (!validDesignations.containsKey(trimmed)) {
                throw new IllegalArgumentException("Unknown designation ID in exclusions: " + trimmed);
            }
            cleaned.add(trimmed);
        }
        String joined = String.join(",", cleaned);
        if (joined.length() > MAX_EXCLUDED_DESIGNATIONS_LENGTH) {
            throw new IllegalArgumentException("Excluded designations list exceeds 500 characters");
        }
        return joined;
    }

    private String validateTemplateName(String rawName) {
        String trimmed = rawName != null ? rawName.trim() : "";
        if (trimmed.length() < PermissionTemplateConstraints.NAME_MIN_LENGTH) {
            throw new IllegalArgumentException("Template name must be at least 2 characters");
        }
        return trimmed;
    }

    private void validateRankBounds(int minWeight, int maxWeight) {
        if (minWeight > maxWeight) {
            throw new IllegalArgumentException("Minimum rank weight cannot exceed maximum rank weight");
        }
    }

    private void assertTemplateUniqueness(String templateId, String name, String fileName) {
        if (templateRepository.existsByTemplateIdIgnoreCase(templateId)) {
            throw new DuplicatePermissionTemplateException("Template ID already exists: " + templateId);
        }
        if (templateRepository.existsByNameIgnoreCase(name)) {
            throw new DuplicatePermissionTemplateException("Template name already exists: " + name);
        }
        if (templateRepository.existsByFileNameIgnoreCase(fileName)) {
            throw new DuplicatePermissionTemplateException("Template file name already exists: " + fileName);
        }
    }

    private void assertTemplateMetadataUniqueness(String templateId, String name, String fileName) {
        if (templateRepository.existsByNameIgnoreCaseAndTemplateIdNotIgnoreCase(name, templateId)) {
            throw new DuplicatePermissionTemplateException("Template name already exists: " + name);
        }
        if (templateRepository.existsByFileNameIgnoreCaseAndTemplateIdNotIgnoreCase(fileName, templateId)) {
            throw new DuplicatePermissionTemplateException("Template file name already exists: " + fileName);
        }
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
