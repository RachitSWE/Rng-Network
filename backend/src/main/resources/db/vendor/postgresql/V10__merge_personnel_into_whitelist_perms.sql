-- Consolidates top-level dashboard.personnel into nested dashboard.whitelist.{staff, roles, perms}
-- Preserves all non-whitelist flags including dashboard.servers.[serverId] entries.

UPDATE role_permissions
SET permissions = (permissions - 'dashboard.personnel') || jsonb_build_object(
    'dashboard.whitelist',
    jsonb_build_object(
        'enabled',
        (
            COALESCE((permissions -> 'dashboard.whitelist' ->> 'enabled')::boolean, FALSE)
            OR COALESCE((permissions -> 'dashboard.personnel' ->> 'enabled')::boolean, FALSE)
        ),
        'staff',
        COALESCE(
            NULLIF(permissions -> 'dashboard.whitelist' -> 'staff', 'null'::jsonb),
            jsonb_build_object(
                'enabled', COALESCE((permissions -> 'dashboard.whitelist' ->> 'enabled')::boolean, FALSE),
                'fullAccess', COALESCE((permissions -> 'dashboard.whitelist' ->> 'fullAccess')::boolean, FALSE)
            )
        ),
        'roles',
        COALESCE(
            NULLIF(permissions -> 'dashboard.whitelist' -> 'roles', 'null'::jsonb),
            NULLIF(permissions -> 'dashboard.personnel' -> 'dashboard.personnel.roles', 'null'::jsonb),
            jsonb_build_object('enabled', FALSE)
        ),
        'perms',
        COALESCE(
            NULLIF(permissions -> 'dashboard.whitelist' -> 'perms', 'null'::jsonb),
            NULLIF(permissions -> 'dashboard.personnel' -> 'dashboard.personnel.perms', 'null'::jsonb),
            jsonb_build_object('enabled', FALSE)
        )
    )
)
WHERE (permissions ? 'dashboard.personnel')
   OR COALESCE(permissions -> 'dashboard.whitelist' ? 'fullAccess', FALSE)
   OR NOT COALESCE(permissions -> 'dashboard.whitelist' ? 'staff', FALSE);
