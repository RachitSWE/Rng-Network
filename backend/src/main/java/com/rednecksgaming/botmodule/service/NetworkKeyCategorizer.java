// Written By: RachitSWE
// LICENSE: All rights reserved
// Year: 2026
package com.rednecksgaming.botmodule.service;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Categorizes network-wide configuration keys into domain-specific operational groups.
 * Strict backend-only logic evaluating both key naming schemes.
 */
@Service
public class NetworkKeyCategorizer {

    public static final String CATEGORY_FINANCE_AND_PAYOUTS = "FINANCE_AND_PAYOUTS";
    public static final String CATEGORY_MODERATION = "MODERATION";
    public static final String CATEGORY_REDNECKS_TOKEN = "REDNECKS_TOKEN";
    public static final String CATEGORY_BOOSTERS_AND_CITIZENSHIP = "BOOSTERS_AND_CITIZENSHIP";
    public static final String CATEGORY_EVENTS_AND_GIVEAWAYS = "EVENTS_AND_GIVEAWAYS";
    public static final String CATEGORY_RNG_RIVALS = "RNG_RIVALS";
    public static final String CATEGORY_STAFF_ROLES = "STAFF_ROLES";
    public static final String CATEGORY_CHANCELLORSHIP = "CHANCELLORSHIP";
    public static final String CATEGORY_MINISTRY_BUDGETS = "MINISTRY_BUDGETS";
    public static final String CATEGORY_MISC = "MISC";

    private static final Map<String, String> CATEGORY_LABELS = new LinkedHashMap<>();

    private static final Set<String> MODERATION_EXACT_KEYS = Set.of(
            "bulk_channel_delete_password",
            "bulk_channel_delete_log_channel",
            "moderation_log_channel",
            "mod_roles",
            "gulag_manager_roles",
            "user_review_channel",
            "warning_threshold",
            "gulag_role",
            "gulag_channel",
            "teacher_roles",
            "party_category",
            "party_admin_roles",
            "hc_chat_channel"
    );

    private static final Set<String> STAFF_ROLE_EXACT_KEYS = Set.of(
            "hc_roles",
            "rng_command_roles",
            "executive_director_roles"
    );

    static {
        CATEGORY_LABELS.put(CATEGORY_FINANCE_AND_PAYOUTS, "Finance and Payouts");
        CATEGORY_LABELS.put(CATEGORY_MODERATION, "Moderation");
        CATEGORY_LABELS.put(CATEGORY_REDNECKS_TOKEN, "Rednecks Token");
        CATEGORY_LABELS.put(CATEGORY_BOOSTERS_AND_CITIZENSHIP, "Boosters and Citizenship");
        CATEGORY_LABELS.put(CATEGORY_EVENTS_AND_GIVEAWAYS, "Events and Giveaways");
        CATEGORY_LABELS.put(CATEGORY_RNG_RIVALS, "RNG Rivals");
        CATEGORY_LABELS.put(CATEGORY_STAFF_ROLES, "Staff Roles");
        CATEGORY_LABELS.put(CATEGORY_CHANCELLORSHIP, "Chancellorship");
        CATEGORY_LABELS.put(CATEGORY_MINISTRY_BUDGETS, "Ministry Budgets");
        CATEGORY_LABELS.put(CATEGORY_MISC, "Miscellaneous");
    }

    /**
     * Categorizes a network key by evaluating its key name.
     * Remaining unclassified keys are assigned to the Miscellaneous category.
     */
    public String categorize(String keyName, String descriptionOrLabel) {
        return categorize(keyName);
    }

    /**
     * Categorizes a network key by evaluating its key name.
     * Remaining unclassified keys are assigned to the Miscellaneous category.
     */
    public String categorize(String keyName) {
        if (keyName == null || keyName.isBlank()) {
            return CATEGORY_MISC;
        }

        String normalizedKey = keyName.trim().toLowerCase();

        // 1. Ministry Budgets
        if (normalizedKey.startsWith("budget_")) {
            return CATEGORY_MINISTRY_BUDGETS;
        }

        // 2. Chancellorship
        if (normalizedKey.startsWith("chancellor_")) {
            return CATEGORY_CHANCELLORSHIP;
        }

        // 3. Staff Roles
        if (STAFF_ROLE_EXACT_KEYS.contains(normalizedKey)
                || normalizedKey.startsWith("minister_")
                || normalizedKey.startsWith("secretary_")) {
            return CATEGORY_STAFF_ROLES;
        }

        // 4. RNG Rivals
        if (normalizedKey.startsWith("rivals_")) {
            return CATEGORY_RNG_RIVALS;
        }

        // 5. Events and Giveaways
        if (normalizedKey.startsWith("event_")
                || normalizedKey.contains("giveaway")) {
            return CATEGORY_EVENTS_AND_GIVEAWAYS;
        }

        // 6. Boosters and Citizenship
        if (normalizedKey.startsWith("booster_")
                || normalizedKey.startsWith("citizen_")) {
            return CATEGORY_BOOSTERS_AND_CITIZENSHIP;
        }

        // 7. Rednecks Token
        if (normalizedKey.startsWith("rt_")) {
            return CATEGORY_REDNECKS_TOKEN;
        }

        if (MODERATION_EXACT_KEYS.contains(normalizedKey)
                || normalizedKey.startsWith("gulag_")
                || normalizedKey.startsWith("bulk_channel_delete")) {
            return CATEGORY_MODERATION;
        }

        // 9. Finance and Payouts
        if (normalizedKey.contains("payout")
                || normalizedKey.endsWith("_ratio")
                || normalizedKey.contains("sp_ratio")
                || normalizedKey.contains("gp_ratio")
                || normalizedKey.equals("financial_log_channel")
                || normalizedKey.equals("sp_log_channel")
                || normalizedKey.equals("gp_log_channel")
                || normalizedKey.equals("rp_log_channel")
                || normalizedKey.equals("financial_allowed_roles")
                || normalizedKey.equals("finance_channel")
                || normalizedKey.equals("rp_cancel_after_days")
                || normalizedKey.equals("payment_log_channel")
                || normalizedKey.equals("point_manager_role")
                || normalizedKey.startsWith("financial_")
                || normalizedKey.startsWith("finance_")) {
            return CATEGORY_FINANCE_AND_PAYOUTS;
        }

        return CATEGORY_MISC;
    }

    public Map<String, List<String>> groupKeys(List<String> keys) {
        Map<String, List<String>> grouped = new LinkedHashMap<>();
        for (String category : CATEGORY_LABELS.keySet()) {
            if (!CATEGORY_MISC.equals(category)) {
                grouped.put(category, new ArrayList<>());
            }
        }

        if (keys != null) {
            for (String key : keys) {
                String category = categorize(key);
                grouped.computeIfAbsent(category, k -> new ArrayList<>()).add(key);
            }
        }

        return grouped;
    }

    public Map<String, String> getCategoryLabels() {
        return new LinkedHashMap<>(CATEGORY_LABELS);
    }
}