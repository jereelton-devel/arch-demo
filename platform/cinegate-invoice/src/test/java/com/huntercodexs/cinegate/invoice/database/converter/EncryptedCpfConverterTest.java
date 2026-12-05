package com.huntercodexs.cinegate.invoice.database.converter;

import com.huntercodexs.cinegate.invoice.config.crypto.FieldCipher;
import com.huntercodexs.cinegate.invoice.domain.Cpf;
import org.junit.After;
import org.junit.Test;

import java.util.Base64;

import static org.junit.Assert.*;

/**
 * Spec 016 (R5): the CPF saved in the column is not the CPF; reading it back gives the same CPF.
 */
public class EncryptedCpfConverterTest {

    private static final String KEY = Base64.getEncoder().encodeToString("0123456789abcdef0123456789abcdef".getBytes());

    private final EncryptedCpfConverter converter = new EncryptedCpfConverter();

    @After
    public void tearDown() {
        EncryptedCpfConverter.use(null);
    }

    @Test
    public void savedTextIsNotTheCpfAndReadsBack() {
        new FieldCipherInstaller(KEY);
        String column = converter.convertToDatabaseColumn(Cpf.of("529.982.247-25"));
        assertFalse(column.contains("52998224725"));
        assertFalse(column.contains("982"));
        assertEquals(Cpf.of("52998224725"), converter.convertToEntityAttribute(column));
    }

    @Test
    public void nullStaysNull() {
        new FieldCipherInstaller(KEY);
        assertNull(converter.convertToDatabaseColumn(null));
        assertNull(converter.convertToEntityAttribute(null));
    }

    @Test(expected = IllegalStateException.class)
    public void withoutCipherNothingIsSavedInPlainText() {
        converter.convertToDatabaseColumn(Cpf.of("52998224725"));
    }

    @Test(expected = IllegalStateException.class)
    public void invalidKeyStopsTheStartup() {
        new FieldCipherInstaller("short");
    }

    @Test
    public void columnWithOtherKeyIsNotReadAsAWrongCpf() {
        EncryptedCpfConverter.use(new FieldCipher(KEY));
        String column = converter.convertToDatabaseColumn(Cpf.of("52998224725"));
        EncryptedCpfConverter.use(new FieldCipher(Base64.getEncoder().encodeToString(new byte[32])));
        try {
            converter.convertToEntityAttribute(column);
            fail();
        } catch (IllegalStateException expected) {
            assertEquals("could not decrypt the value", expected.getMessage());
        }
    }
}
