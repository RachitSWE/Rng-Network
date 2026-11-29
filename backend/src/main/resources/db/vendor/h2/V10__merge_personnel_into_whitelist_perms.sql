-- H2-compatible Flyway V10 migration consolidating dashboard.personnel into dashboard.whitelist.{staff, roles, perms}.

CREATE ALIAS IF NOT EXISTS RNG_MIGRATE_V10_PERMS AS $$
@CODE
String migrate(String rawJson) {
    if (rawJson == null || rawJson.isBlank()) {
        return rawJson;
    }
    org.h2.util.json.JSONValue parsed = org.h2.util.json.JSONStringSource.parse(
            rawJson, new org.h2.util.json.JSONValueTarget());
    if (!(parsed instanceof org.h2.util.json.JSONObject root)) {
        return rawJson;
    }
    org.h2.util.json.JSONObject oldPersonnel = root.getFirst("dashboard.personnel") instanceof org.h2.util.json.JSONObject o ? o : null;
    org.h2.util.json.JSONObject oldWhitelist = root.getFirst("dashboard.whitelist") instanceof org.h2.util.json.JSONObject o ? o : null;
    if (oldPersonnel == null
            && oldWhitelist != null
            && oldWhitelist.getFirst("staff") != null
            && oldWhitelist.getFirst("fullAccess") == null) {
        return rawJson;
    }
    boolean oldWhitelistEnabled = oldWhitelist != null && oldWhitelist.getFirst("enabled") == org.h2.util.json.JSONBoolean.TRUE;
    boolean oldPersonnelEnabled = oldPersonnel != null && oldPersonnel.getFirst("enabled") == org.h2.util.json.JSONBoolean.TRUE;
    boolean mergedWhitelistEnabled = oldWhitelistEnabled || oldPersonnelEnabled;

    org.h2.util.json.JSONObject existingStaff = oldWhitelist != null && oldWhitelist.getFirst("staff") instanceof org.h2.util.json.JSONObject o ? o : null;
    boolean staffEnabled = existingStaff != null
            ? existingStaff.getFirst("enabled") == org.h2.util.json.JSONBoolean.TRUE
            : oldWhitelistEnabled;
    boolean fullAccess = existingStaff != null
            ? existingStaff.getFirst("fullAccess") == org.h2.util.json.JSONBoolean.TRUE
            : (oldWhitelist != null && oldWhitelist.getFirst("fullAccess") == org.h2.util.json.JSONBoolean.TRUE);

    org.h2.util.json.JSONObject existingRoles = oldWhitelist != null && oldWhitelist.getFirst("roles") instanceof org.h2.util.json.JSONObject o ? o : null;
    org.h2.util.json.JSONObject legacyRoles = oldPersonnel != null && oldPersonnel.getFirst("dashboard.personnel.roles") instanceof org.h2.util.json.JSONObject o ? o : null;
    boolean rolesEnabled = existingRoles != null
            ? existingRoles.getFirst("enabled") == org.h2.util.json.JSONBoolean.TRUE
            : (legacyRoles != null && legacyRoles.getFirst("enabled") == org.h2.util.json.JSONBoolean.TRUE);

    org.h2.util.json.JSONObject existingPerms = oldWhitelist != null && oldWhitelist.getFirst("perms") instanceof org.h2.util.json.JSONObject o ? o : null;
    org.h2.util.json.JSONObject legacyPerms = oldPersonnel != null && oldPersonnel.getFirst("dashboard.personnel.perms") instanceof org.h2.util.json.JSONObject o ? o : null;
    boolean permsEnabled = existingPerms != null
            ? existingPerms.getFirst("enabled") == org.h2.util.json.JSONBoolean.TRUE
            : (legacyPerms != null && legacyPerms.getFirst("enabled") == org.h2.util.json.JSONBoolean.TRUE);

    String whitelistJson = "{\"enabled\":" + mergedWhitelistEnabled
            + ",\"staff\":{\"enabled\":" + staffEnabled + ",\"fullAccess\":" + fullAccess + "}"
            + ",\"roles\":{\"enabled\":" + rolesEnabled + "}"
            + ",\"perms\":{\"enabled\":" + permsEnabled + "}}";

    StringBuilder sb = new StringBuilder("{");
    boolean first = true;
    boolean wroteWhitelist = false;
    for (java.util.Map.Entry<String, org.h2.util.json.JSONValue> entry : root.getMembers()) {
        String key = entry.getKey();
        if ("dashboard.personnel".equals(key)) {
            continue;
        }
        if (!first) {
            sb.append(',');
        }
        first = false;
        sb.append('"').append(key.replace("\\", "\\\\").replace("\"", "\\\"")).append("\":");
        if ("dashboard.whitelist".equals(key)) {
            sb.append(whitelistJson);
            wroteWhitelist = true;
        } else {
            sb.append(entry.getValue().toString());
        }
    }
    if (!wroteWhitelist) {
        if (!first) {
            sb.append(',');
        }
        sb.append("\"dashboard.whitelist\":").append(whitelistJson);
    }
    return sb.append('}').toString();
}
$$;

UPDATE role_permissions
SET permissions = CAST((RNG_MIGRATE_V10_PERMS(CAST(permissions AS VARCHAR)) FORMAT JSON) AS JSONB)
WHERE permissions IS NOT NULL;

DROP ALIAS IF EXISTS RNG_MIGRATE_V10_PERMS;
