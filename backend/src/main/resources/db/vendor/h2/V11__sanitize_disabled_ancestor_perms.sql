-- H2-compatible Flyway V11 migration sanitizing disabled-ancestor dormant true flags in role_permissions.

CREATE ALIAS IF NOT EXISTS RNG_SANITIZE_V11_PERMS AS $$
@CODE
String sanitize(String rawJson) {
    if (rawJson == null || rawJson.isBlank()) {
        return rawJson;
    }
    org.h2.util.json.JSONValue parsed = org.h2.util.json.JSONStringSource.parse(
            rawJson, new org.h2.util.json.JSONValueTarget());
    if (!(parsed instanceof org.h2.util.json.JSONObject root)) {
        return rawJson;
    }
    boolean dashboardEnabled = isNodeEnabled(root.getFirst("dashboard"));
    StringBuilder sb = new StringBuilder("{");
    boolean first = true;
    for (java.util.Map.Entry<String, org.h2.util.json.JSONValue> entry : root.getMembers()) {
        if (!first) {
            sb.append(',');
        }
        first = false;
        String key = entry.getKey();
        org.h2.util.json.JSONValue val = entry.getValue();
        appendKey(sb, key);
        if (!dashboardEnabled && key.startsWith("dashboard.")) {
            appendZeroed(sb, val, null);
        } else if ("dashboard.whitelist".equals(key) && val instanceof org.h2.util.json.JSONObject wlObj) {
            appendWhitelist(sb, wlObj);
        } else if ("dashboard.servers".equals(key) && val instanceof org.h2.util.json.JSONObject srvsObj) {
            appendServers(sb, srvsObj);
        } else {
            sb.append(val.toString());
        }
    }
    return sb.append('}').toString();
}

static boolean isNodeEnabled(org.h2.util.json.JSONValue node) {
    return node instanceof org.h2.util.json.JSONObject obj
            && obj.getFirst("enabled") == org.h2.util.json.JSONBoolean.TRUE;
}

static void appendKey(StringBuilder sb, String key) {
    sb.append('"').append(key.replace("\\", "\\\\").replace("\"", "\\\"")).append("\":");
}

static void appendZeroed(StringBuilder sb, org.h2.util.json.JSONValue val, String excludedKey) {
    if (val instanceof org.h2.util.json.JSONBoolean) {
        sb.append("false");
    } else if (val instanceof org.h2.util.json.JSONObject obj) {
        sb.append('{');
        boolean first = true;
        for (java.util.Map.Entry<String, org.h2.util.json.JSONValue> e : obj.getMembers()) {
            if (!first) {
                sb.append(',');
            }
            first = false;
            appendKey(sb, e.getKey());
            if (excludedKey != null && excludedKey.equals(e.getKey())) {
                sb.append(e.getValue().toString());
            } else {
                appendZeroed(sb, e.getValue(), null);
            }
        }
        sb.append('}');
    } else {
        sb.append(val.toString());
    }
}

static void appendWhitelist(StringBuilder sb, org.h2.util.json.JSONObject wlObj) {
    if (!isNodeEnabled(wlObj)) {
        appendZeroed(sb, wlObj, "enabled");
        return;
    }
    sb.append('{');
    boolean first = true;
    for (java.util.Map.Entry<String, org.h2.util.json.JSONValue> e : wlObj.getMembers()) {
        if (!first) {
            sb.append(',');
        }
        first = false;
        appendKey(sb, e.getKey());
        if ("staff".equals(e.getKey())
                && e.getValue() instanceof org.h2.util.json.JSONObject staffObj
                && !isNodeEnabled(staffObj)) {
            appendZeroed(sb, staffObj, "enabled");
        } else {
            sb.append(e.getValue().toString());
        }
    }
    sb.append('}');
}

static void appendServers(StringBuilder sb, org.h2.util.json.JSONObject srvsObj) {
    if (!isNodeEnabled(srvsObj)) {
        appendZeroed(sb, srvsObj, "enabled");
        return;
    }
    sb.append('{');
    boolean first = true;
    for (java.util.Map.Entry<String, org.h2.util.json.JSONValue> e : srvsObj.getMembers()) {
        if (!first) {
            sb.append(',');
        }
        first = false;
        appendKey(sb, e.getKey());
        if ("dashboard.servers.[serverId]".equals(e.getKey())
                && e.getValue() instanceof org.h2.util.json.JSONObject colObj) {
            sb.append('{');
            boolean firstSrv = true;
            for (java.util.Map.Entry<String, org.h2.util.json.JSONValue> srv : colObj.getMembers()) {
                if (!firstSrv) {
                    sb.append(',');
                }
                firstSrv = false;
                appendKey(sb, srv.getKey());
                if (srv.getValue() instanceof org.h2.util.json.JSONObject srvObj && !isNodeEnabled(srvObj)) {
                    appendZeroed(sb, srvObj, "enabled");
                } else {
                    sb.append(srv.getValue().toString());
                }
            }
            sb.append('}');
        } else {
            sb.append(e.getValue().toString());
        }
    }
    sb.append('}');
}
$$;

UPDATE role_permissions
SET permissions = CAST((RNG_SANITIZE_V11_PERMS(CAST(permissions AS VARCHAR)) FORMAT JSON) AS JSONB)
WHERE permissions IS NOT NULL;

DROP ALIAS IF EXISTS RNG_SANITIZE_V11_PERMS;
