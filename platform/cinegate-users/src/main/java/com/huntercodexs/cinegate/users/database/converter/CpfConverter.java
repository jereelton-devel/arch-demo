package com.huntercodexs.cinegate.users.database.converter;

import com.huntercodexs.cinegate.users.domain.Cpf;

import javax.persistence.AttributeConverter;
import javax.persistence.Converter;

@Converter
public class CpfConverter implements AttributeConverter<Cpf, String> {

    @Override
    public String convertToDatabaseColumn(Cpf attribute) {
        return attribute == null ? null : attribute.value();
    }

    @Override
    public Cpf convertToEntityAttribute(String column) {
        return column == null ? null : Cpf.of(column);
    }
}
