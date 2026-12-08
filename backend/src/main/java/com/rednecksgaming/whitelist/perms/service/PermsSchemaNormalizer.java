// Written By: RachitSWE
// LICENSE: All rights reserved
// Year: 2026
package com.rednecksgaming.whitelist.perms.service;

import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Normalizes and constructs canonical JSONB permission trees aligned with {@code dashboard.whitelist}
 * ({@code staff}, {@code roles}, {@code perms}) and active managed Discord server slugs.
 */
@Component
public class PermsSchemaNormalizer {

    private static final int MAX_SANITIZE_DEPTH = 10;

    private static final List<String> SERVER_SUB_FLAGS = List.of(
            "enabled", "settings", "botconfig", "embeds", "analytics"
    );

    /**
     * Builds a fresh canonical permission tree with all flags initialized to {@code allEnabled}.
     *
     * @param allEnabled  default boolean state (true for R9/R8, false for R7-R0)
     * @param serverSlugs active managed Discord server slugs
     * @return mutable canonical permission tree
     */
    public Map<String, Object> buildDefaultTree(boolean allEnabled, Collection<String> serverSlugs) {
        Map<String, Object> serversMap = new LinkedHashMap<>();
        if (serverSlugs != null) {
            for (String slug : serverSlugs) {
                if (slug != null && !slug.isBlank()) {
                    serversMap.put(slug, buildServerFlags(allEnabled));
                }
            }
        }

        Map<String, Object> root = new LinkedHashMap<>();
        root.put("dashboard", mutableFlagMap("enabled", allEnabled));

        Map<String, Object> serversSection = new LinkedHashMap<>();
        serversSection.put("enabled", allEnabled);
        serversSection.put("dashboard.servers.[serverId]", serversMap);
        root.put("dashboard.servers", serversSection);

        root.put("dashboard.embeds", mutableFlagMap("enabled", allEnabled));
        root.put("dashboard.botconfig", mutableFlagMap("enabled", allEnabled));

        Map<String, Object> whitelistSection = new LinkedHashMap<>();
        whitelistSection.put("enabled", allEnabled);
        Map<String, Object> staffSection = new LinkedHashMap<>();
        staffSection.put("enabled", allEnabled);
        staffSection.put("fullAccess", allEnabled);
        whitelistSection.put("staff", staffSection);
        whitelistSection.put("roles", mutableFlagMap("enabled", allEnabled));
        whitelistSection.put("perms", mutableFlagMap("enabled", allEnabled));
        root.put("dashboard.whitelist", whitelistSection);

        root.put("dashboard.account", mutableFlagMap("enabled", allEnabled));
        return root;
    }

    /**
     * Ensures a persisted permission tree contains all canonical sections and active managed servers
     * without overwriting any explicitly configured boolean values.
     *
     * @param rawPermissions persisted JSONB map (may be partial or null)
     * @param serverSlugs    active managed server slugs
     * @param rankWeight     role rank weight used when initializing missing server entries
     * @return normalized mutable permission tree
     */
    public Map<String, Object> normalize(
            Map<String, Object> rawPermissions,
            Collection<String> serverSlugs,
            int rankWeight
    ) {
        Map<String, Object> base = buildDefaultTree(false, List.of());
        if (rawPermissions != null) {
            mergePreservingExisting(base, upgradeLegacyPermissions(rawPermissions));
        }

        boolean defaultForUnseededServer = isEnabledTrue(base.get("dashboard")) && extractServersSectionEnabled(base);
        ensureActiveServers(base, serverSlugs, defaultForUnseededServer);
        return sanitizeDisabledAncestors(base);
    }

    /**
     * Masks every descendant {@code Boolean} leaf beneath a disabled ancestor to {@code false},
     * including cross-key sibling dependencies under top-level {@code dashboard.enabled == false}
     * and bare {@code Boolean} sub-flags on server entries.
     *
     * @param rawTree persisted or submitted permission tree
     * @return mutable, ancestor-consistent permission tree safe for storage and union evaluation
     */
    public Map<String, Object> sanitizeDisabledAncestors(Map<String, Object> rawTree) {
        if (rawTree == null || rawTree.isEmpty()) {
            return new LinkedHashMap<>();
        }
        Map<String, Object> sanitized = cloneToMutableMap(rawTree);
        if (!isEnabledTrue(sanitized.get("dashboard"))) {
            for (String key : List.copyOf(sanitized.keySet())) {
                if (key.startsWith("dashboard.")) {
                    Object val = sanitized.get(key);
                    if (val instanceof Boolean) {
                        sanitized.put(key, Boolean.FALSE);
                    } else if (val instanceof Map<?, ?> nested) {
                        Map<String, Object> mutableChild = cloneToMutableMap(nested);
                        zeroBooleansInMap(mutableChild, null, 0);
                        sanitized.put(key, mutableChild);
                    }
                }
            }
            return sanitized;
        }

        sanitizeWhitelistSection(sanitized);
        sanitizeServersSection(sanitized);
        return sanitized;
    }

    private void sanitizeWhitelistSection(Map<String, Object> root) {
        if (!(root.get("dashboard.whitelist") instanceof Map<?, ?>)) {
            return;
        }
        Map<String, Object> whitelistMap = ensureChildMap(root, "dashboard.whitelist");
        if (!isEnabledTrue(whitelistMap)) {
            zeroBooleansInMap(whitelistMap, "enabled", 0);
            return;
        }
        if (whitelistMap.get("staff") instanceof Map<?, ?>) {
            Map<String, Object> staffMap = ensureChildMap(whitelistMap, "staff");
            if (!isEnabledTrue(staffMap)) {
                zeroBooleansInMap(staffMap, "enabled", 0);
            }
        }
    }

    private void sanitizeServersSection(Map<String, Object> root) {
        if (!(root.get("dashboard.servers") instanceof Map<?, ?>)) {
            return;
        }
        Map<String, Object> serversSection = ensureChildMap(root, "dashboard.servers");
        if (!isEnabledTrue(serversSection)) {
            zeroBooleansInMap(serversSection, "enabled", 0);
            return;
        }
        if (!(serversSection.get("dashboard.servers.[serverId]") instanceof Map<?, ?>)) {
            return;
        }
        Map<String, Object> serverCollection = ensureChildMap(serversSection, "dashboard.servers.[serverId]");
        for (String slug : List.copyOf(serverCollection.keySet())) {
            if (serverCollection.get(slug) instanceof Map<?, ?>) {
                Map<String, Object> serverNode = ensureChildMap(serverCollection, slug);
                if (!isEnabledTrue(serverNode)) {
                    zeroBooleansInMap(serverNode, "enabled", 0);
                }
            }
        }
    }

    private void zeroBooleansInMap(Map<String, Object> target, String excludedKey, int depth) {
        if (depth > MAX_SANITIZE_DEPTH) {
            return;
        }
        for (String key : List.copyOf(target.keySet())) {
            if (excludedKey != null && excludedKey.equals(key)) {
                continue;
            }
            Object val = target.get(key);
            if (val instanceof Boolean) {
                target.put(key, Boolean.FALSE);
            } else if (val instanceof Map<?, ?> nested) {
                Map<String, Object> mutableChild = cloneToMutableMap(nested);
                zeroBooleansInMap(mutableChild, null, depth + 1);
                target.put(key, mutableChild);
            }
        }
    }

    private boolean isEnabledTrue(Object nodeObj) {
        return nodeObj instanceof Map<?, ?> map && Boolean.TRUE.equals(map.get("enabled"));
    }

    private Map<String, Object> upgradeLegacyPermissions(Map<String, Object> rawPermissions) {
        Object personnelRaw = rawPermissions.get("dashboard.personnel");
        Object whitelistRaw = rawPermissions.get("dashboard.whitelist");
        Map<?, ?> oldPersonnel = personnelRaw instanceof Map<?, ?> m ? m : null;
        Map<?, ?> oldWhitelist = whitelistRaw instanceof Map<?, ?> m ? m : null;
        boolean hasLegacyKeys = oldPersonnel != null
                || (oldWhitelist != null && (oldWhitelist.containsKey("fullAccess") || !oldWhitelist.containsKey("staff")));
        if (!hasLegacyKeys) {
            return rawPermissions;
        }

        Map<String, Object> upgraded = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : rawPermissions.entrySet()) {
            if (!"dashboard.personnel".equals(entry.getKey())) {
                upgraded.put(entry.getKey(), entry.getValue());
            }
        }

        boolean oldWhitelistEnabled = readBool(oldWhitelist, "enabled");
        boolean oldPersonnelEnabled = readBool(oldPersonnel, "enabled");
        Map<?, ?> existingStaff = readChildMap(oldWhitelist, "staff");
        Map<?, ?> existingRoles = readChildMap(oldWhitelist, "roles");
        Map<?, ?> legacyRoles = readChildMap(oldPersonnel, "dashboard.personnel.roles");
        Map<?, ?> existingPerms = readChildMap(oldWhitelist, "perms");
        Map<?, ?> legacyPerms = readChildMap(oldPersonnel, "dashboard.personnel.perms");

        Map<String, Object> whitelistNode = new LinkedHashMap<>();
        whitelistNode.put("enabled", oldWhitelistEnabled || oldPersonnelEnabled);

        Map<String, Object> staffNode = new LinkedHashMap<>();
        staffNode.put("enabled", existingStaff != null ? readBool(existingStaff, "enabled") : oldWhitelistEnabled);
        staffNode.put("fullAccess", readBool(existingStaff, "fullAccess") || readBool(oldWhitelist, "fullAccess"));
        whitelistNode.put("staff", staffNode);

        boolean rolesEnabled = readBool(existingRoles, "enabled") || readBool(legacyRoles, "enabled");
        whitelistNode.put("roles", mutableFlagMap("enabled", rolesEnabled));

        boolean permsEnabled = readBool(existingPerms, "enabled") || readBool(legacyPerms, "enabled");
        whitelistNode.put("perms", mutableFlagMap("enabled", permsEnabled));

        upgraded.put("dashboard.whitelist", whitelistNode);
        return upgraded;
    }

    private boolean readBool(Map<?, ?> map, String key) {
        return map != null && Boolean.TRUE.equals(map.get(key));
    }

    private Map<?, ?> readChildMap(Map<?, ?> map, String key) {
        if (map == null) {
            return null;
        }
        return map.get(key) instanceof Map<?, ?> child ? child : null;
    }

    private void ensureActiveServers(
            Map<String, Object> root,
            Collection<String> serverSlugs,
            boolean defaultServerFlag
    ) {
        if (serverSlugs == null || serverSlugs.isEmpty()) {
            return;
        }
        Map<String, Object> serversSection = ensureChildMap(root, "dashboard.servers");
        Map<String, Object> serverCollection = ensureChildMap(serversSection, "dashboard.servers.[serverId]");

        for (String slug : serverSlugs) {
            if (slug == null || slug.isBlank()) {
                continue;
            }
            Object existingServerNode = serverCollection.get(slug);
            if (existingServerNode instanceof Map<?, ?> existingMap) {
                Map<String, Object> normalizedServer = cloneToMutableMap(existingMap);
                boolean serverEnabled = Boolean.TRUE.equals(normalizedServer.get("enabled"));
                for (String flag : SERVER_SUB_FLAGS) {
                    if ("enabled".equals(flag)) {
                        normalizedServer.put(flag, serverEnabled);
                    } else {
                        Object existingSub = normalizedServer.get(flag);
                        if (existingSub instanceof Boolean b) {
                            normalizedServer.put(flag, mutableFlagMap("enabled", b));
                        } else if (!(existingSub instanceof Map<?, ?>)) {
                            normalizedServer.put(flag, mutableFlagMap("enabled", serverEnabled));
                        }
                    }
                }
                serverCollection.put(slug, normalizedServer);
            } else {
                serverCollection.put(slug, buildServerFlags(defaultServerFlag));
            }
        }
    }

    private boolean extractServersSectionEnabled(Map<String, Object> root) {
        Object serversNode = root.get("dashboard.servers");
        if (serversNode instanceof Map<?, ?> serversMap) {
            Object enabled = serversMap.get("enabled");
            if (enabled instanceof Boolean b) {
                return b;
            }
        }
        return false;
    }

    private void mergePreservingExisting(Map<String, Object> target, Map<?, ?> source) {
        for (Map.Entry<?, ?> entry : source.entrySet()) {
            if (!(entry.getKey() instanceof String key) || entry.getValue() == null) {
                continue;
            }
            Object sourceVal = entry.getValue();
            if (sourceVal instanceof Map<?, ?> sourceMap) {
                Map<String, Object> targetChild = ensureChildMap(target, key);
                mergePreservingExisting(targetChild, sourceMap);
            } else {
                target.put(key, sourceVal);
            }
        }
    }

    private Map<String, Object> ensureChildMap(Map<String, Object> parent, String key) {
        Object existing = parent.get(key);
        if (existing instanceof Map<?, ?> existingMap) {
            Map<String, Object> mutable = cloneToMutableMap(existingMap);
            parent.put(key, mutable);
            return mutable;
        }
        Map<String, Object> created = new LinkedHashMap<>();
        parent.put(key, created);
        return created;
    }

    private Map<String, Object> cloneToMutableMap(Map<?, ?> source) {
        Map<String, Object> copy = new LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : source.entrySet()) {
            if (entry.getKey() instanceof String k && entry.getValue() != null) {
                if (entry.getValue() instanceof Map<?, ?> nested) {
                    copy.put(k, cloneToMutableMap(nested));
                } else {
                    copy.put(k, entry.getValue());
                }
            }
        }
        return copy;
    }

    private Map<String, Object> buildServerFlags(boolean enabled) {
        Map<String, Object> flags = new LinkedHashMap<>();
        flags.put("enabled", enabled);
        for (String flag : SERVER_SUB_FLAGS) {
            if (!"enabled".equals(flag)) {
                flags.put(flag, mutableFlagMap("enabled", enabled));
            }
        }
        return flags;
    }

    private Map<String, Object> mutableFlagMap(String key, boolean value) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put(key, value);
        return map;
    }
}
