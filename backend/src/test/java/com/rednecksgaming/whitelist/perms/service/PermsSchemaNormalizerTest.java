// Written By: RachitSWE
// LICENSE: All rights reserved
// Year: 2026
package com.rednecksgaming.whitelist.perms.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class PermsSchemaNormalizerTest {

    private final PermsSchemaNormalizer normalizer = new PermsSchemaNormalizer();

    @Test
    @DisplayName("Root Sibling Gate: dashboard.enabled=false masks all dashboard.* sibling trees to false")
    void shouldMaskAllDashboardSiblingsWhenRootDashboardDisabled() {
        Map<String, Object> raw = new LinkedHashMap<>();
        raw.put("dashboard", Map.of("enabled", false));
        raw.put("dashboard.embeds", Map.of("enabled", true));
        raw.put("dashboard.botconfig", Map.of("enabled", true));
        raw.put("dashboard.account", Map.of("enabled", true));
        raw.put("dashboard.whitelist", Map.of(
                "enabled", true,
                "staff", Map.of("enabled", true, "fullAccess", true),
                "roles", Map.of("enabled", true),
                "perms", Map.of("enabled", true)
        ));
        raw.put("dashboard.servers", Map.of(
                "enabled", true,
                "dashboard.servers.[serverId]", Map.of(
                        "rng-main", Map.of(
                                "enabled", true,
                                "settings", Map.of("enabled", true),
                                "embeds", true
                        )
                )
        ));

        Map<String, Object> sanitized = normalizer.sanitizeDisabledAncestors(raw);

        assertThat(extractBool(sanitized, "dashboard", "enabled")).isFalse();
        assertThat(extractBool(sanitized, "dashboard.embeds", "enabled")).isFalse();
        assertThat(extractBool(sanitized, "dashboard.botconfig", "enabled")).isFalse();
        assertThat(extractBool(sanitized, "dashboard.account", "enabled")).isFalse();
        assertThat(extractBool(sanitized, "dashboard.whitelist", "enabled")).isFalse();
        assertThat(extractBool(sanitized, "dashboard.whitelist", "staff", "enabled")).isFalse();
        assertThat(extractBool(sanitized, "dashboard.whitelist", "staff", "fullAccess")).isFalse();
        assertThat(extractBool(sanitized, "dashboard.whitelist", "roles", "enabled")).isFalse();
        assertThat(extractBool(sanitized, "dashboard.whitelist", "perms", "enabled")).isFalse();
        assertThat(extractBool(sanitized, "dashboard.servers", "enabled")).isFalse();
        assertThat(extractBool(sanitized, "dashboard.servers", "dashboard.servers.[serverId]", "rng-main", "enabled")).isFalse();
        assertThat(extractBool(sanitized, "dashboard.servers", "dashboard.servers.[serverId]", "rng-main", "settings", "enabled")).isFalse();
        assertThat(extractBool(sanitized, "dashboard.servers", "dashboard.servers.[serverId]", "rng-main", "embeds")).isFalse();
    }

    @Test
    @DisplayName("Server Gates: clamps stale/unlisted server slugs and bare Boolean sub-flags when servers or slug disabled")
    void shouldClampUnlistedSlugsAndBareBooleanSubFlags() {
        Map<String, Object> raw = new LinkedHashMap<>();
        raw.put("dashboard", Map.of("enabled", true));
        raw.put("dashboard.servers", Map.of(
                "enabled", false,
                "dashboard.servers.[serverId]", Map.of(
                        "stale-slug", Map.of(
                                "enabled", true,
                                "settings", Map.of("enabled", true),
                                "embeds", true
                        )
                )
        ));

        Map<String, Object> withDisabledSection = normalizer.normalize(raw, List.of(), 9);
        assertThat(extractBool(withDisabledSection, "dashboard.servers", "dashboard.servers.[serverId]", "stale-slug", "enabled")).isFalse();
        assertThat(extractBool(withDisabledSection, "dashboard.servers", "dashboard.servers.[serverId]", "stale-slug", "settings", "enabled")).isFalse();
        assertThat(extractBool(withDisabledSection, "dashboard.servers", "dashboard.servers.[serverId]", "stale-slug", "embeds")).isFalse();

        Map<String, Object> enabledSectionDisabledSlug = new LinkedHashMap<>();
        enabledSectionDisabledSlug.put("dashboard", Map.of("enabled", true));
        enabledSectionDisabledSlug.put("dashboard.servers", Map.of(
                "enabled", true,
                "dashboard.servers.[serverId]", Map.of(
                        "rng-hq", Map.of(
                                "enabled", false,
                                "settings", Map.of("enabled", true),
                                "embeds", true
                        ),
                        "rng-events", Map.of(
                                "enabled", true,
                                "analytics", true
                        )
                )
        ));

        Map<String, Object> sanitizedPerSlug = normalizer.sanitizeDisabledAncestors(enabledSectionDisabledSlug);
        assertThat(extractBool(sanitizedPerSlug, "dashboard.servers", "dashboard.servers.[serverId]", "rng-hq", "enabled")).isFalse();
        assertThat(extractBool(sanitizedPerSlug, "dashboard.servers", "dashboard.servers.[serverId]", "rng-hq", "settings", "enabled")).isFalse();
        assertThat(extractBool(sanitizedPerSlug, "dashboard.servers", "dashboard.servers.[serverId]", "rng-hq", "embeds")).isFalse();
        assertThat(extractBool(sanitizedPerSlug, "dashboard.servers", "dashboard.servers.[serverId]", "rng-events", "enabled")).isTrue();
        assertThat(extractBool(sanitizedPerSlug, "dashboard.servers", "dashboard.servers.[serverId]", "rng-events", "analytics")).isTrue();
    }

    @Test
    @DisplayName("Rank 9/8 defaultForUnseededServer respects explicit false dashboard or servers flags and fail-closes missing enabled")
    void shouldRespectDisabledAncestorsEvenForHighCommandRankWeight() {
        Map<String, Object> explicitServersOff = Map.of(
                "dashboard", Map.of("enabled", true),
                "dashboard.servers", Map.of("enabled", false)
        );
        Map<String, Object> normalizedR9 = normalizer.normalize(explicitServersOff, List.of("brand-new-guild"), 9);
        assertThat(extractBool(normalizedR9, "dashboard.servers", "dashboard.servers.[serverId]", "brand-new-guild", "enabled")).isFalse();
        assertThat(extractBool(normalizedR9, "dashboard.servers", "dashboard.servers.[serverId]", "brand-new-guild", "settings", "enabled")).isFalse();

        Map<String, Object> nullEnabled = new LinkedHashMap<>();
        nullEnabled.put("dashboard", Map.of("enabled", true));
        Map<String, Object> whitelistMap = new LinkedHashMap<>();
        whitelistMap.put("enabled", null);
        whitelistMap.put("roles", Map.of("enabled", true));
        nullEnabled.put("dashboard.whitelist", whitelistMap);

        Map<String, Object> sanitized = normalizer.sanitizeDisabledAncestors(nullEnabled);
        assertThat(extractBool(sanitized, "dashboard.whitelist", "roles", "enabled")).isFalse();

        Map<String, Object> partialServerMap = new LinkedHashMap<>();
        partialServerMap.put("dashboard", Map.of("enabled", true));
        Map<String, Object> srv1NullEnabled = new LinkedHashMap<>();
        srv1NullEnabled.put("enabled", null);
        srv1NullEnabled.put("settings", Map.of("enabled", true));
        srv1NullEnabled.put("embeds", true);
        partialServerMap.put("dashboard.servers", Map.of(
                "enabled", true,
                "dashboard.servers.[serverId]", Map.of("srv-1", srv1NullEnabled)
        ));

        Map<String, Object> normalizedPartial = normalizer.normalize(partialServerMap, List.of("srv-1", "srv-new"), 9);
        assertThat(extractBool(normalizedPartial, "dashboard.servers", "dashboard.servers.[serverId]", "srv-1", "enabled")).isFalse();
        assertThat(extractBool(normalizedPartial, "dashboard.servers", "dashboard.servers.[serverId]", "srv-1", "settings", "enabled")).isFalse();
        assertThat(extractBool(normalizedPartial, "dashboard.servers", "dashboard.servers.[serverId]", "srv-1", "embeds", "enabled")).isFalse();
        assertThat(extractBool(normalizedPartial, "dashboard.servers", "dashboard.servers.[serverId]", "srv-new", "enabled")).isTrue();
    }

    @Test
    @DisplayName("Handles null and empty trees without error and does not mutate caller input")
    void shouldHandleNullAndPreserveCallerImmutability() {
        assertThat(normalizer.sanitizeDisabledAncestors(null)).isEmpty();
        assertThat(normalizer.sanitizeDisabledAncestors(Map.of())).isEmpty();

        Map<String, Object> input = Map.of(
                "dashboard", Map.of("enabled", false),
                "dashboard.embeds", Map.of("enabled", true)
        );
        Map<String, Object> result = normalizer.sanitizeDisabledAncestors(input);
        assertThat(extractBool(input, "dashboard.embeds", "enabled")).isTrue();
        assertThat(extractBool(result, "dashboard.embeds", "enabled")).isFalse();
    }

    private boolean extractBool(Map<String, Object> root, String... path) {
        Object current = root;
        for (String segment : path) {
            if (!(current instanceof Map<?, ?> map)) {
                return false;
            }
            current = map.get(segment);
        }
        return Boolean.TRUE.equals(current);
    }
}
