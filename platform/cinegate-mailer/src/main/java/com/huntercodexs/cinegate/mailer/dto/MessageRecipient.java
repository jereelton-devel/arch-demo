package com.huntercodexs.cinegate.mailer.dto;

/**
 * Which address of the user receives the message (spec 017). The address always comes from CINEGATE-USERS, never
 * from the caller.
 */
public enum MessageRecipient {
    /*the e-mail of the account (default)*/
    ACCOUNT_EMAIL,
    /*the new e-mail waiting for confirmation (e-mail change)*/
    PENDING_EMAIL
}
