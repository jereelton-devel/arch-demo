package com.huntercodexs.cinegate.order.domain;

/**
 * Holder shown on the tickets e-mail (spec 016, R9): first name + initial of the last name ("Maria S.") and the CPF
 * already masked by CINEGATE-USERS ("***.982.247-**"), when there is one. The complete CPF never gets here.
 */
public final class TicketHolder {

    private static final String MASKED_CPF = "\\*\\*\\*\\.[0-9]{3}\\.[0-9]{3}-\\*\\*";

    private final String shortName;
    private final String maskedDocument;

    private TicketHolder(String shortName, String maskedDocument) {
        this.shortName = shortName;
        this.maskedDocument = maskedDocument;
    }

    /** Null when there is no name. A document that is not a masked CPF is ignored (never shown). */
    public static TicketHolder of(String fullName, String maskedDocument) {
        if (fullName == null || fullName.trim().isEmpty()) {
            return null;
        }
        String[] parts = fullName.trim().split("\\s+");
        String shortName = parts.length == 1 ? parts[0] : parts[0] + " " + parts[parts.length - 1].charAt(0) + ".";
        String document = maskedDocument != null && maskedDocument.matches(MASKED_CPF) ? maskedDocument : null;
        return new TicketHolder(shortName, document);
    }

    public String shortName() {
        return shortName;
    }

    public String maskedDocument() {
        return maskedDocument;
    }

    @Override
    public String toString() {
        return maskedDocument == null ? shortName : shortName + " (CPF " + maskedDocument + ")";
    }
}
