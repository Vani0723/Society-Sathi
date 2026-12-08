package com.societystaff.model;

/** How a flat got its club membership. Only CLAIM ever needs the admin. */
public enum MembershipSource {
    /** Admin added the flat by hand. */
    ADMIN,
    /** From the member list the admin uploaded (office records). */
    OFFICE_LIST,
    /** Resident said "I'm a member" and the admin confirmed it. */
    CLAIM,
    /** Resident joined or renewed and paid in the app. */
    PAYMENT
}
