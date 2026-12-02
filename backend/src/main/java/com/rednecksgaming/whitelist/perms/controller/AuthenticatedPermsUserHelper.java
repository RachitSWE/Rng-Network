// Written By: RachitSWE
// LICENSE: All rights reserved
// Year: 2026
package com.rednecksgaming.whitelist.perms.controller;

import com.rednecksgaming.identity.domain.User;
import com.rednecksgaming.identity.repository.UserRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;

/**
 * Resolves the authenticated {@link User} principal for whitelist permission controllers.
 */
final class AuthenticatedPermsUserHelper {

    private AuthenticatedPermsUserHelper() {
    }

    static User resolveAuthenticatedUser(Authentication authentication, UserRepository userRepository) {
        if (authentication == null || !authentication.isAuthenticated() || authentication.getPrincipal() == null) {
            throw new AccessDeniedException("Unauthenticated caller");
        }
        Long userId = extractUserId(authentication.getPrincipal());
        return userRepository.findById(userId)
                .orElseThrow(() -> new AccessDeniedException("Authenticated user not found"));
    }

    private static Long extractUserId(Object principal) {
        if (principal instanceof Long id) {
            return id;
        }
        if (principal instanceof Number num) {
            return num.longValue();
        }
        if (principal instanceof String str) {
            try {
                return Long.valueOf(str.trim());
            } catch (NumberFormatException ex) {
                throw new AccessDeniedException("Invalid user principal format");
            }
        }
        throw new AccessDeniedException("Unsupported authentication principal");
    }
}
