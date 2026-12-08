-- H2-compatible Flyway V12 migration establishing permission_templates schema and canonical defaults.

CREATE TABLE IF NOT EXISTS permission_templates (
    template_id VARCHAR(100) PRIMARY KEY,
    name VARCHAR(150) NOT NULL,
    file_name VARCHAR(150) NOT NULL,
    rank_code VARCHAR(20) NOT NULL,
    min_rank_weight INT NOT NULL,
    max_rank_weight INT NOT NULL,
    excluded_designations VARCHAR(500) NOT NULL DEFAULT '',
    display_order INT NOT NULL DEFAULT 0,
    permissions JSONB NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    updated_by VARCHAR(100),
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_permission_templates_name UNIQUE (name),
    CONSTRAINT uq_permission_templates_file_name UNIQUE (file_name)
);

CREATE INDEX IF NOT EXISTS idx_permission_templates_display_order ON permission_templates (display_order ASC);

INSERT INTO permission_templates (
    template_id,
    name,
    file_name,
    rank_code,
    min_rank_weight,
    max_rank_weight,
    excluded_designations,
    display_order,
    permissions,
    version,
    updated_by
)
SELECT
    seed.template_id,
    seed.name,
    seed.file_name,
    seed.rank_code,
    seed.min_rank_weight,
    seed.max_rank_weight,
    seed.excluded_designations,
    seed.display_order,
    CAST(
        JSON_OBJECT(
            'dashboard' VALUE JSON_OBJECT('enabled' VALUE false),
            'dashboard.servers' VALUE JSON_OBJECT(
                'enabled' VALUE false,
                'dashboard.servers.[serverId]' VALUE JSON_OBJECT()
            ),
            'dashboard.embeds' VALUE JSON_OBJECT('enabled' VALUE false),
            'dashboard.botconfig' VALUE JSON_OBJECT('enabled' VALUE false),
            'dashboard.whitelist' VALUE JSON_OBJECT(
                'enabled' VALUE false,
                'staff' VALUE JSON_OBJECT('enabled' VALUE false, 'fullAccess' VALUE false),
                'roles' VALUE JSON_OBJECT('enabled' VALUE false),
                'perms' VALUE JSON_OBJECT('enabled' VALUE false)
            ),
            'dashboard.account' VALUE JSON_OBJECT('enabled' VALUE false)
        )
        AS JSONB
    ),
    0,
    'SYSTEM_SEED'
FROM (
    VALUES
        ('tpl_executive_director', 'Executive Director Profile', 'executive_director_profile.json', 'R6', 6, 6, '', 1),
        ('tpl_minister', 'Minister Profile', 'minister_profile.json', 'R5', 5, 5, 'des_supreme,des_chancellory', 2),
        ('tpl_secretary', 'Secretary Profile', 'secretary_profile.json', 'R4', 4, 4, 'des_supreme,des_chancellory', 3),
        ('tpl_staff', 'Staff Profile', 'staff_profile.json', 'R0-R3', 0, 3, '', 4)
) AS seed(template_id, name, file_name, rank_code, min_rank_weight, max_rank_weight, excluded_designations, display_order)
WHERE NOT EXISTS (
    SELECT 1 FROM permission_templates pt WHERE pt.template_id = seed.template_id
);
