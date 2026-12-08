// Written By: RachitSWE
// LICENSE: All rights reserved
// Year: 2026
package com.rednecksgaming.whitelist.perms;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
class RolePermissionsFlywayTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    @DisplayName("Flyway V9+V10 preserves all 28 canonical roles matching designation_roles")
    void shouldSeedAll28CanonicalRolesInRolePermissions() {
        Integer permCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM role_permissions", Integer.class);
        Integer desRoleCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM designation_roles", Integer.class);

        assertThat(permCount).isEqualTo(28);
        assertThat(permCount).isEqualTo(desRoleCount);
    }

    @Test
    @DisplayName("Flyway V10 migrates R9 and R8 into nested dashboard.whitelist without dashboard.personnel")
    void shouldSeedSupremeR9AndR8AllTrue() throws Exception {
        List<String> supremePayloads = jdbcTemplate.queryForList(
                "SELECT permissions FROM role_permissions WHERE role_id IN ('des_supreme:Chief High Command', 'des_supreme:High Command')",
                String.class
        );

        assertThat(supremePayloads).hasSize(2);
        for (String json : supremePayloads) {
            Map<String, Object> tree = objectMapper.readValue(json, new TypeReference<Map<String, Object>>() {});
            assertThat(tree).doesNotContainKey("dashboard.personnel");
            assertThat(extractBool(tree, "dashboard", "enabled")).isTrue();
            assertThat(extractBool(tree, "dashboard.servers", "enabled")).isTrue();
            assertThat(extractBool(tree, "dashboard.embeds", "enabled")).isTrue();
            assertThat(extractBool(tree, "dashboard.botconfig", "enabled")).isTrue();
            assertThat(extractBool(tree, "dashboard.whitelist", "enabled")).isTrue();
            assertThat(extractBool(tree, "dashboard.whitelist", "staff", "enabled")).isTrue();
            assertThat(extractBool(tree, "dashboard.whitelist", "staff", "fullAccess")).isTrue();
            assertThat(extractBool(tree, "dashboard.whitelist", "roles", "enabled")).isTrue();
            assertThat(extractBool(tree, "dashboard.whitelist", "perms", "enabled")).isTrue();
            assertThat(extractMapKeys(tree, "dashboard.whitelist")).doesNotContain("fullAccess");
            assertThat(extractBool(tree, "dashboard.account", "enabled")).isTrue();
        }
    }

    @Test
    @DisplayName("Flyway V10 migrates all R7-R0 roles (26 roles) with nested flags disabled and zero dashboard.personnel")
    void shouldSeedR7ThroughR0AllFalse() throws Exception {
        List<String> subordinatePayloads = jdbcTemplate.queryForList(
                "SELECT permissions FROM role_permissions WHERE rank_weight < 8",
                String.class
        );

        assertThat(subordinatePayloads).hasSize(26);
        for (String json : subordinatePayloads) {
            Map<String, Object> tree = objectMapper.readValue(json, new TypeReference<Map<String, Object>>() {});
            assertThat(tree).doesNotContainKey("dashboard.personnel");
            assertThat(extractBool(tree, "dashboard", "enabled")).isFalse();
            assertThat(extractBool(tree, "dashboard.servers", "enabled")).isFalse();
            assertThat(extractBool(tree, "dashboard.embeds", "enabled")).isFalse();
            assertThat(extractBool(tree, "dashboard.botconfig", "enabled")).isFalse();
            assertThat(extractBool(tree, "dashboard.whitelist", "enabled")).isFalse();
            assertThat(extractBool(tree, "dashboard.whitelist", "staff", "enabled")).isFalse();
            assertThat(extractBool(tree, "dashboard.whitelist", "staff", "fullAccess")).isFalse();
            assertThat(extractBool(tree, "dashboard.whitelist", "roles", "enabled")).isFalse();
            assertThat(extractBool(tree, "dashboard.whitelist", "perms", "enabled")).isFalse();
            assertThat(extractMapKeys(tree, "dashboard.whitelist")).doesNotContain("fullAccess");
            assertThat(extractBool(tree, "dashboard.account", "enabled")).isFalse();
        }
    }

    @Test
    @DisplayName("Flyway V10 merges legacy personnel=true & whitelist=false into whitelist=true & staff=false while preserving servers")
    void shouldMergeLegacyPersonnelIntoWhitelistPreservingServers() throws Exception {
        DriverManagerDataSource ds = new DriverManagerDataSource(
                "jdbc:h2:mem:flyway_v10_synthetic;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
                "sa",
                ""
        );
        Flyway.configure()
                .dataSource(ds)
                .locations("classpath:db/migration", "classpath:db/vendor/h2")
                .target("9")
                .load()
                .migrate();

        JdbcTemplate syntheticJdbc = new JdbcTemplate(ds);
        String legacyPayload = """
                {
                  "dashboard": {"enabled": true},
                  "dashboard.servers": {
                    "enabled": true,
                    "dashboard.servers.[serverId]": {
                      "rng-hq": {"enabled": true, "dashboard.servers.[serverId].embeds": {"enabled": false}}
                    }
                  },
                  "dashboard.embeds": {"enabled": true},
                  "dashboard.botconfig": {"enabled": false},
                  "dashboard.personnel": {
                    "enabled": true,
                    "dashboard.personnel.roles": {"enabled": true},
                    "dashboard.personnel.perms": {"enabled": false}
                  },
                  "dashboard.whitelist": {"enabled": false, "fullAccess": true},
                  "dashboard.account": {"enabled": true}
                }
                """;
        syntheticJdbc.update(
                "UPDATE role_permissions SET permissions = CAST((? FORMAT JSON) AS JSONB) WHERE role_id = 'des_tech:Junior Dev'",
                legacyPayload
        );

        Flyway.configure()
                .dataSource(ds)
                .locations("classpath:db/migration", "classpath:db/vendor/h2")
                .target("10")
                .load()
                .migrate();

        String migratedJson = syntheticJdbc.queryForObject(
                "SELECT permissions FROM role_permissions WHERE role_id = 'des_tech:Junior Dev'",
                String.class
        );
        Map<String, Object> tree = objectMapper.readValue(migratedJson, new TypeReference<Map<String, Object>>() {});

        assertThat(tree).doesNotContainKey("dashboard.personnel");
        assertThat(extractBool(tree, "dashboard.whitelist", "enabled")).isTrue();
        assertThat(extractBool(tree, "dashboard.whitelist", "staff", "enabled")).isFalse();
        assertThat(extractBool(tree, "dashboard.whitelist", "staff", "fullAccess")).isTrue();
        assertThat(extractBool(tree, "dashboard.whitelist", "roles", "enabled")).isTrue();
        assertThat(extractBool(tree, "dashboard.whitelist", "perms", "enabled")).isFalse();
        assertThat(extractMapKeys(tree, "dashboard.whitelist")).doesNotContain("fullAccess");
        assertThat(extractBool(tree, "dashboard.servers", "dashboard.servers.[serverId]", "rng-hq", "enabled")).isTrue();
    }

    @Test
    @DisplayName("Flyway V11 scrubs dormant true descendants beneath disabled ancestors across all 5 hierarchy vectors")
    void shouldSanitizeDormantTrueDescendantsInV11() throws Exception {
        DriverManagerDataSource ds = new DriverManagerDataSource(
                "jdbc:h2:mem:flyway_v11_sanitize;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
                "sa",
                ""
        );
        Flyway.configure()
                .dataSource(ds)
                .locations("classpath:db/migration", "classpath:db/vendor/h2")
                .target("10")
                .load()
                .migrate();

        JdbcTemplate syntheticJdbc = new JdbcTemplate(ds);
        String dirtyDashboardOff = """
                {
                  "dashboard": {"enabled": false},
                  "dashboard.embeds": {"enabled": true},
                  "dashboard.whitelist": {
                    "enabled": true,
                    "staff": {"enabled": true, "fullAccess": true},
                    "roles": {"enabled": true},
                    "perms": {"enabled": true}
                  },
                  "dashboard.servers": {
                    "enabled": true,
                    "dashboard.servers.[serverId]": {}
                  }
                }
                """;
        String dirtySectionAndSlugOff = """
                {
                  "dashboard": {"enabled": true},
                  "dashboard.whitelist": {
                    "enabled": true,
                    "staff": {"enabled": false, "fullAccess": true},
                    "roles": {"enabled": true},
                    "perms": {"enabled": false}
                  },
                  "dashboard.servers": {
                    "enabled": true,
                    "dashboard.servers.[serverId]": {
                      "rng-hq": {"enabled": false, "settings": {"enabled": true}, "embeds": true},
                      "rng-ops": {"enabled": true, "analytics": true}
                    }
                  }
                }
                """;
        syntheticJdbc.update(
                "UPDATE role_permissions SET permissions = CAST((? FORMAT JSON) AS JSONB) WHERE role_id = 'des_tech:Junior Dev'",
                dirtyDashboardOff
        );
        syntheticJdbc.update(
                "UPDATE role_permissions SET permissions = CAST((? FORMAT JSON) AS JSONB) WHERE role_id = 'des_finances:Regional treasurer'",
                dirtySectionAndSlugOff
        );

        Flyway.configure()
                .dataSource(ds)
                .locations("classpath:db/migration", "classpath:db/vendor/h2")
                .load()
                .migrate();

        Map<String, Object> rootOffTree = objectMapper.readValue(
                syntheticJdbc.queryForObject("SELECT permissions FROM role_permissions WHERE role_id = 'des_tech:Junior Dev'", String.class),
                new TypeReference<Map<String, Object>>() {}
        );
        assertThat(extractBool(rootOffTree, "dashboard", "enabled")).isFalse();
        assertThat(extractBool(rootOffTree, "dashboard.embeds", "enabled")).isFalse();
        assertThat(extractBool(rootOffTree, "dashboard.whitelist", "enabled")).isFalse();
        assertThat(extractBool(rootOffTree, "dashboard.whitelist", "staff", "fullAccess")).isFalse();
        assertThat(extractBool(rootOffTree, "dashboard.whitelist", "roles", "enabled")).isFalse();
        assertThat(extractBool(rootOffTree, "dashboard.servers", "enabled")).isFalse();

        Map<String, Object> subOffTree = objectMapper.readValue(
                syntheticJdbc.queryForObject("SELECT permissions FROM role_permissions WHERE role_id = 'des_finances:Regional treasurer'", String.class),
                new TypeReference<Map<String, Object>>() {}
        );
        assertThat(extractBool(subOffTree, "dashboard.whitelist", "staff", "enabled")).isFalse();
        assertThat(extractBool(subOffTree, "dashboard.whitelist", "staff", "fullAccess")).isFalse();
        assertThat(extractBool(subOffTree, "dashboard.whitelist", "roles", "enabled")).isTrue();
        assertThat(extractBool(subOffTree, "dashboard.servers", "dashboard.servers.[serverId]", "rng-hq", "enabled")).isFalse();
        assertThat(extractBool(subOffTree, "dashboard.servers", "dashboard.servers.[serverId]", "rng-hq", "settings", "enabled")).isFalse();
        assertThat(extractBool(subOffTree, "dashboard.servers", "dashboard.servers.[serverId]", "rng-hq", "embeds")).isFalse();
        assertThat(extractBool(subOffTree, "dashboard.servers", "dashboard.servers.[serverId]", "rng-ops", "enabled")).isTrue();
        assertThat(extractBool(subOffTree, "dashboard.servers", "dashboard.servers.[serverId]", "rng-ops", "analytics")).isTrue();
    }

    private java.util.Set<String> extractMapKeys(Map<String, Object> root, String key) {
        Object value = root.get(key);
        if (!(value instanceof Map<?, ?> map)) {
            return java.util.Set.of();
        }
        return map.keySet().stream().map(String::valueOf).collect(java.util.stream.Collectors.toSet());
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
