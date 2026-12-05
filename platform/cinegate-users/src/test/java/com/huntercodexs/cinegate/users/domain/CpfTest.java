package com.huntercodexs.cinegate.users.domain;

import com.huntercodexs.cinegate.users.database.converter.CpfConverter;
import org.junit.Test;

import static org.junit.Assert.*;

public class CpfTest {

    @Test
    public void acceptsDigitsAndFormattedValue() {
        assertEquals("52998224725", Cpf.of("52998224725").value());
        assertEquals("52998224725", Cpf.of(" 529.982.247-25 ").value());
        assertEquals(Cpf.of("11144477735"), Cpf.of("111.444.777-35"));
        assertEquals("12345678909", Cpf.of("12345678909").value());
    }

    @Test
    public void rejectsWrongCheckDigits() {
        assertFalse(Cpf.isValid("52998224726"));
        assertFalse(Cpf.isValid("52998224715"));
        assertFalse(Cpf.isValid("12345678900"));
    }

    @Test
    public void rejectsRepeatedDigitsAndBadShapes() {
        assertFalse(Cpf.isValid("11111111111"));
        assertFalse(Cpf.isValid("00000000000"));
        assertFalse(Cpf.isValid("5299822472"));
        assertFalse(Cpf.isValid("529982247250"));
        assertFalse(Cpf.isValid("529.982.24725"));
        assertFalse(Cpf.isValid("5299822472a"));
        assertFalse(Cpf.isValid(""));
        assertFalse(Cpf.isValid(null));
    }

    @Test(expected = IllegalArgumentException.class)
    public void ofThrowsOnInvalidValue() {
        Cpf.of("52998224726");
    }

    @Test
    public void toStringIsMasked() {
        assertEquals("***.982.247-**", Cpf.of("52998224725").toString());
        assertFalse(Cpf.of("52998224725").toString().contains("52998224725"));
    }

    @Test
    public void converterRoundTrip() {
        CpfConverter converter = new CpfConverter();
        assertEquals("52998224725", converter.convertToDatabaseColumn(Cpf.of("529.982.247-25")));
        assertEquals(Cpf.of("52998224725"), converter.convertToEntityAttribute("52998224725"));
        assertNull(converter.convertToDatabaseColumn(null));
        assertNull(converter.convertToEntityAttribute(null));
    }
}
