package com.huntercodexs.cinegate.invoice.database.converter;

import com.huntercodexs.cinegate.invoice.config.crypto.FieldCipher;
import com.huntercodexs.cinegate.invoice.domain.Cpf;

import javax.persistence.AttributeConverter;
import javax.persistence.Converter;

/**
 * Keeps the buyer CPF encrypted in the column (spec 016, R5). Hibernate 5.2 creates the converters itself (not as
 * Spring beans), so the cipher is installed once at startup by {@link FieldCipherInstaller}.
 */
@Converter
public class EncryptedCpfConverter implements AttributeConverter<Cpf, String> {

    private static volatile FieldCipher cipher;

    public static void use(FieldCipher fieldCipher) {
        cipher = fieldCipher;
    }

    private static FieldCipher cipher() {
        FieldCipher current = cipher;
        if (current == null) {
            throw new IllegalStateException("cipher of personal data not configured");
        }
        return current;
    }

    @Override
    public String convertToDatabaseColumn(Cpf attribute) {
        return attribute == null ? null : cipher().encrypt(attribute.value());
    }

    @Override
    public Cpf convertToEntityAttribute(String column) {
        return column == null ? null : Cpf.of(cipher().decrypt(column));
    }
}
