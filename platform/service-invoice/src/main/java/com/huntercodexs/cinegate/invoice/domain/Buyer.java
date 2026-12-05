package com.huntercodexs.cinegate.invoice.domain;

import lombok.EqualsAndHashCode;

/**
 * Buyer shown on the invoice ("CPF na nota", spec 016): only when the customer chose it at checkout. The CPF is
 * personal data: stored encrypted, masked in the common responses, complete only for the partner that issued it.
 */
@EqualsAndHashCode
public final class Buyer {

    public static final int NAME_MAX = 120;

    private final String name;
    private final Cpf document;

    private Buyer(String name, Cpf document) {
        if (name == null || name.trim().isEmpty() || name.trim().length() > NAME_MAX) {
            throw new IllegalArgumentException("buyer name must have 1-" + NAME_MAX + " characters");
        }
        if (document == null) {
            throw new IllegalArgumentException("buyer document is required");
        }
        this.name = name.trim();
        this.document = document;
    }

    public static Buyer of(String name, Cpf document) {
        return new Buyer(name, document);
    }

    public String name() {
        return name;
    }

    public Cpf document() {
        return document;
    }

    /*never the complete CPF (logs, toString of the entities)*/
    @Override
    public String toString() {
        return "Buyer(" + document.masked() + ")";
    }
}
