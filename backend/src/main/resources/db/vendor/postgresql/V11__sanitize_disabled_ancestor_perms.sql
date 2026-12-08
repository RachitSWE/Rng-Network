-- Sanitizes persisted role_permissions JSONB trees by clamping all descendant true flags
-- beneath any disabled ancestor (root dashboard sibling, dashboard.whitelist, staff,
-- dashboard.servers, and per-server slugs) to false without violating NOT NULL or failing on empty maps.

CREATE OR REPLACE FUNCTION rng_v11_zero_booleans(node jsonb, excluded_key text DEFAULT NULL)
RETURNS jsonb
LANGUAGE sql
IMMUTABLE
AS $$
    SELECT CASE
        WHEN node IS NULL THEN NULL
        WHEN jsonb_typeof(node) = 'boolean' THEN 'false'::jsonb
        WHEN jsonb_typeof(node) = 'object' THEN COALESCE(
            (
                SELECT jsonb_object_agg(
                    e.key,
                    CASE
                        WHEN excluded_key IS NOT NULL AND e.key = excluded_key THEN e.value
                        ELSE rng_v11_zero_booleans(e.value, NULL)
                    END
                )
                FROM jsonb_each(node) AS e(key, value)
            ),
            '{}'::jsonb
        )
        ELSE node
    END;
$$;

CREATE OR REPLACE FUNCTION rng_v11_sanitize_perms(perms jsonb)
RETURNS jsonb
LANGUAGE sql
IMMUTABLE
AS $$
    SELECT CASE
        WHEN perms IS NULL OR jsonb_typeof(perms) <> 'object' THEN perms
        WHEN jsonb_typeof(perms -> 'dashboard') <> 'object'
             OR COALESCE(perms -> 'dashboard' -> 'enabled', 'false'::jsonb) IS DISTINCT FROM 'true'::jsonb
        THEN COALESCE(
            (
                SELECT jsonb_object_agg(
                    e.key,
                    CASE
                        WHEN e.key LIKE 'dashboard.%' THEN rng_v11_zero_booleans(e.value, NULL)
                        ELSE e.value
                    END
                )
                FROM jsonb_each(perms) AS e(key, value)
            ),
            '{}'::jsonb
        )
        ELSE (
            perms
            || CASE
                WHEN jsonb_typeof(perms -> 'dashboard.whitelist') = 'object' THEN
                    jsonb_build_object(
                        'dashboard.whitelist',
                        CASE
                            WHEN COALESCE(perms -> 'dashboard.whitelist' -> 'enabled', 'false'::jsonb) IS DISTINCT FROM 'true'::jsonb
                            THEN rng_v11_zero_booleans(perms -> 'dashboard.whitelist', 'enabled')
                            WHEN jsonb_typeof(perms -> 'dashboard.whitelist' -> 'staff') = 'object'
                                 AND COALESCE(perms -> 'dashboard.whitelist' -> 'staff' -> 'enabled', 'false'::jsonb) IS DISTINCT FROM 'true'::jsonb
                            THEN (perms -> 'dashboard.whitelist')
                                 || jsonb_build_object(
                                     'staff',
                                     rng_v11_zero_booleans(perms -> 'dashboard.whitelist' -> 'staff', 'enabled')
                                 )
                            ELSE perms -> 'dashboard.whitelist'
                        END
                    )
                ELSE '{}'::jsonb
            END
            || CASE
                WHEN jsonb_typeof(perms -> 'dashboard.servers') = 'object' THEN
                    jsonb_build_object(
                        'dashboard.servers',
                        CASE
                            WHEN COALESCE(perms -> 'dashboard.servers' -> 'enabled', 'false'::jsonb) IS DISTINCT FROM 'true'::jsonb
                            THEN rng_v11_zero_booleans(perms -> 'dashboard.servers', 'enabled')
                            WHEN jsonb_typeof(perms -> 'dashboard.servers' -> 'dashboard.servers.[serverId]') = 'object'
                            THEN (perms -> 'dashboard.servers')
                                 || jsonb_build_object(
                                     'dashboard.servers.[serverId]',
                                     COALESCE(
                                         (
                                             SELECT jsonb_object_agg(
                                                 s.key,
                                                 CASE
                                                     WHEN jsonb_typeof(s.value) = 'object'
                                                          AND COALESCE(s.value -> 'enabled', 'false'::jsonb) IS DISTINCT FROM 'true'::jsonb
                                                     THEN rng_v11_zero_booleans(s.value, 'enabled')
                                                     ELSE s.value
                                                 END
                                             )
                                             FROM jsonb_each(perms -> 'dashboard.servers' -> 'dashboard.servers.[serverId]') AS s(key, value)
                                         ),
                                         '{}'::jsonb
                                     )
                                 )
                            ELSE perms -> 'dashboard.servers'
                        END
                    )
                ELSE '{}'::jsonb
            END
        )
    END;
$$;

UPDATE role_permissions
SET permissions = rng_v11_sanitize_perms(permissions)
WHERE permissions IS NOT NULL
  AND permissions IS DISTINCT FROM rng_v11_sanitize_perms(permissions);

DROP FUNCTION IF EXISTS rng_v11_sanitize_perms(jsonb);
DROP FUNCTION IF EXISTS rng_v11_zero_booleans(jsonb, text);
