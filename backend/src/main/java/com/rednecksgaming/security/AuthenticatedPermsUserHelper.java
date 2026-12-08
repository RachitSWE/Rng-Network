// Written By: RachitSWE
// LICENSE: All rights reserved
// Year: 2026
package com.rednecksgaming.security;

import com.rednecksgaming.identity.domain.User;
import com.rednecksgaming.identity.repository.UserRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;

/**
 * Resolves the authenticated {@link User} entity from Spring Security {@link Authentication} principals.
 */
public final class AuthenticatedPermsUserHelper {

    private AuthenticatedPermsUserHelper() {
    }

    /**
     * Extracts the numeric user identifier from {@code authentication} and fetches the persisted {@link User}.
     *
     * @param authentication active Spring Security authentication
     * @param userRepository repository used to load the authenticated user
     * @return resolved {@link User} entity
     */
    public static User resolveAuthenticatedUser(Authentication authentication, UserRepository userRepository) {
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
