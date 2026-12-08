// Written By: RachitSWE
// LICENSE: All rights reserved
// Year: 2026
package com.rednecksgaming.botmodule.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class NetworkKeyCategorizerTest {

    private NetworkKeyCategorizer categorizer;

    @BeforeEach
    void setUp() {
        categorizer = new NetworkKeyCategorizer();
    }

    @Test
    @DisplayName("categorizes Rednecks Token keys starting with rt_ properly")
    void testRednecksTokenKeys() {
        assertThat(categorizer.categorize("rt_bonus_r1_role"))
                .isEqualTo(NetworkKeyCategorizer.CATEGORY_REDNECKS_TOKEN);
        assertThat(categorizer.categorize("rt_rate", "Token exchange rate"))
                .isEqualTo(NetworkKeyCategorizer.CATEGORY_REDNECKS_TOKEN);
        assertThat(categorizer.categorize("rt_log_channel"))
                .isEqualTo(NetworkKeyCategorizer.CATEGORY_REDNECKS_TOKEN);
    }

    @Test
    @DisplayName("categorizes RNG Rivals keys starting with rivals_ properly")
    void testRivalsKeys() {
        assertThat(categorizer.categorize("rivals_abuse_channel"))
                .isEqualTo(NetworkKeyCategorizer.CATEGORY_RNG_RIVALS);
        assertThat(categorizer.categorize("rivals_season_id"))
                .isEqualTo(NetworkKeyCategorizer.CATEGORY_RNG_RIVALS);
    }

    @Test
    @DisplayName("categorizes events and giveaways keys properly")
    void testEventsAndGiveawaysKeys() {
        assertThat(categorizer.categorize("event_approval_channel"))
                .isEqualTo(NetworkKeyCategorizer.CATEGORY_EVENTS_AND_GIVEAWAYS);
        assertThat(categorizer.categorize("giveaway_log_channel"))
                .isEqualTo(NetworkKeyCategorizer.CATEGORY_EVENTS_AND_GIVEAWAYS);
        assertThat(categorizer.categorize("weekly_giveaway_roles"))
                .isEqualTo(NetworkKeyCategorizer.CATEGORY_EVENTS_AND_GIVEAWAYS);
    }

    @Test
    @DisplayName("categorizes ministry budget and chancellorship keys properly")
    void testGovernanceSubCategories() {
        assertThat(categorizer.categorize("budget_defense"))
                .isEqualTo(NetworkKeyCategorizer.CATEGORY_MINISTRY_BUDGETS);
        assertThat(categorizer.categorize("chancellor_audit_channel"))
                .isEqualTo(NetworkKeyCategorizer.CATEGORY_CHANCELLORSHIP);
    }

    @Test
    @DisplayName("categorizes staff role exact keys and prefixes properly")
    void testStaffRoleKeys() {
        assertThat(categorizer.categorize("hc_roles"))
                .isEqualTo(NetworkKeyCategorizer.CATEGORY_STAFF_ROLES);
        assertThat(categorizer.categorize("rng_command_roles"))
                .isEqualTo(NetworkKeyCategorizer.CATEGORY_STAFF_ROLES);
        assertThat(categorizer.categorize("executive_director_roles"))
                .isEqualTo(NetworkKeyCategorizer.CATEGORY_STAFF_ROLES);
        assertThat(categorizer.categorize("minister_defense_role"))
                .isEqualTo(NetworkKeyCategorizer.CATEGORY_STAFF_ROLES);
        assertThat(categorizer.categorize("secretary_of_state"))
                .isEqualTo(NetworkKeyCategorizer.CATEGORY_STAFF_ROLES);
    }

    @Test
    @DisplayName("categorizes booster and citizenship keys properly")
    void testBoostersAndCitizenshipKeys() {
        assertThat(categorizer.categorize("booster_perk_role"))
                .isEqualTo(NetworkKeyCategorizer.CATEGORY_BOOSTERS_AND_CITIZENSHIP);
        assertThat(categorizer.categorize("citizen_verification_channel"))
                .isEqualTo(NetworkKeyCategorizer.CATEGORY_BOOSTERS_AND_CITIZENSHIP);
    }

    @Test
    @DisplayName("categorizes exact and prefixed moderation keys properly")
    void testModerationKeys() {
        assertThat(categorizer.categorize("moderation_log_channel"))
                .isEqualTo(NetworkKeyCategorizer.CATEGORY_MODERATION);
        assertThat(categorizer.categorize("mod_roles"))
                .isEqualTo(NetworkKeyCategorizer.CATEGORY_MODERATION);
        assertThat(categorizer.categorize("teacher_roles"))
                .isEqualTo(NetworkKeyCategorizer.CATEGORY_MODERATION);
        assertThat(categorizer.categorize("party_category"))
                .isEqualTo(NetworkKeyCategorizer.CATEGORY_MODERATION);
        assertThat(categorizer.categorize("party_admin_roles"))
                .isEqualTo(NetworkKeyCategorizer.CATEGORY_MODERATION);
        assertThat(categorizer.categorize("hc_chat_channel"))
                .isEqualTo(NetworkKeyCategorizer.CATEGORY_MODERATION);
        assertThat(categorizer.categorize("gulag_appeal_channel"))
                .isEqualTo(NetworkKeyCategorizer.CATEGORY_MODERATION);
        assertThat(categorizer.categorize("bulk_channel_delete_confirm_role"))
                .isEqualTo(NetworkKeyCategorizer.CATEGORY_MODERATION);
    }

    @Test
    @DisplayName("categorizes finance and payouts keys properly")
    void testFinanceAndPayoutsKeys() {
        assertThat(categorizer.categorize("sp_ratio"))
                .isEqualTo(NetworkKeyCategorizer.CATEGORY_FINANCE_AND_PAYOUTS);
        assertThat(categorizer.categorize("gp_ratio"))
                .isEqualTo(NetworkKeyCategorizer.CATEGORY_FINANCE_AND_PAYOUTS);
        assertThat(categorizer.categorize("weekly_payout_cap"))
                .isEqualTo(NetworkKeyCategorizer.CATEGORY_FINANCE_AND_PAYOUTS);
        assertThat(categorizer.categorize("financial_log_channel"))
                .isEqualTo(NetworkKeyCategorizer.CATEGORY_FINANCE_AND_PAYOUTS);
        assertThat(categorizer.categorize("finance_channel"))
                .isEqualTo(NetworkKeyCategorizer.CATEGORY_FINANCE_AND_PAYOUTS);
        assertThat(categorizer.categorize("sp_log_channel"))
                .isEqualTo(NetworkKeyCategorizer.CATEGORY_FINANCE_AND_PAYOUTS);
        assertThat(categorizer.categorize("gp_log_channel"))
                .isEqualTo(NetworkKeyCategorizer.CATEGORY_FINANCE_AND_PAYOUTS);
        assertThat(categorizer.categorize("rp_log_channel"))
                .isEqualTo(NetworkKeyCategorizer.CATEGORY_FINANCE_AND_PAYOUTS);
        assertThat(categorizer.categorize("rp_cancel_after_days"))
                .isEqualTo(NetworkKeyCategorizer.CATEGORY_FINANCE_AND_PAYOUTS);
        assertThat(categorizer.categorize("payment_log_channel"))
                .isEqualTo(NetworkKeyCategorizer.CATEGORY_FINANCE_AND_PAYOUTS);
        assertThat(categorizer.categorize("point_manager_role"))
                .isEqualTo(NetworkKeyCategorizer.CATEGORY_FINANCE_AND_PAYOUTS);
    }

    @Test
    @DisplayName("falls back to MISC for blank or unknown keys and ignores description noise")
    void testMiscFallbackAndKeyOnlyCategorization() {
        assertThat(categorizer.categorize(null))
                .isEqualTo(NetworkKeyCategorizer.CATEGORY_MISC);
        assertThat(categorizer.categorize("   "))
                .isEqualTo(NetworkKeyCategorizer.CATEGORY_MISC);
        assertThat(categorizer.categorize("custom_flag", "mentions payout and gulag"))
                .isEqualTo(NetworkKeyCategorizer.CATEGORY_MISC);
    }

    @Test
    @DisplayName("groups keys by category and exposes all 10 category labels")
    void testGroupKeysAndCategoryLabels() {
        Map<String, List<String>> grouped = categorizer.groupKeys(List.of(
                "sp_ratio",
                "hc_chat_channel",
                "unknown_setting"
        ));

        assertThat(grouped.get(NetworkKeyCategorizer.CATEGORY_FINANCE_AND_PAYOUTS))
                .containsExactly("sp_ratio");
        assertThat(grouped.get(NetworkKeyCategorizer.CATEGORY_MODERATION))
                .containsExactly("hc_chat_channel");
        assertThat(grouped.get(NetworkKeyCategorizer.CATEGORY_MISC))
                .containsExactly("unknown_setting");

        Map<String, String> labels = categorizer.getCategoryLabels();
        assertThat(labels).containsExactly(
                Map.entry(NetworkKeyCategorizer.CATEGORY_FINANCE_AND_PAYOUTS, "Finance and Payouts"),
                Map.entry(NetworkKeyCategorizer.CATEGORY_MODERATION, "Moderation"),
                Map.entry(NetworkKeyCategorizer.CATEGORY_REDNECKS_TOKEN, "Rednecks Token"),
                Map.entry(NetworkKeyCategorizer.CATEGORY_BOOSTERS_AND_CITIZENSHIP, "Boosters and Citizenship"),
                Map.entry(NetworkKeyCategorizer.CATEGORY_EVENTS_AND_GIVEAWAYS, "Events and Giveaways"),
                Map.entry(NetworkKeyCategorizer.CATEGORY_RNG_RIVALS, "RNG Rivals"),
                Map.entry(NetworkKeyCategorizer.CATEGORY_STAFF_ROLES, "Staff Roles"),
                Map.entry(NetworkKeyCategorizer.CATEGORY_CHANCELLORSHIP, "Chancellorship"),
                Map.entry(NetworkKeyCategorizer.CATEGORY_MINISTRY_BUDGETS, "Ministry Budgets"),
                Map.entry(NetworkKeyCategorizer.CATEGORY_MISC, "Miscellaneous")
        );
    }
}
