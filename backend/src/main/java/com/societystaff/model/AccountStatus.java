package com.societystaff.model;

/**
 * UNVERIFIED: signed up, email not confirmed yet.
 * PENDING: older sign-ups waiting for society admin approval.
 * DISABLED: blocked by the admin.
 */
public enum AccountStatus {
    UNVERIFIED, PENDING, ACTIVE, DISABLED
}
