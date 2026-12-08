// Written By: RachitSWE
// LICENSE: All rights reserved
// Year: 2026
package com.rednecksgaming.whitelist.perms.exception;

/**
 * Thrown when creating a permission template collides with an existing ID, name, or filename.
 */
public class DuplicatePermissionTemplateException extends RuntimeException {

    public DuplicatePermissionTemplateException(String message) {
        super(message);
    }
}
