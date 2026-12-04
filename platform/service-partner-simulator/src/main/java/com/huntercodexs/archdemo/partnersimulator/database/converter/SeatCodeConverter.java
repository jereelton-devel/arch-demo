package com.huntercodexs.archdemo.partnersimulator.database.converter;

import com.huntercodexs.archdemo.partnersimulator.domain.SeatCode;

import javax.persistence.AttributeConverter;
import javax.persistence.Converter;

@Converter
public class SeatCodeConverter implements AttributeConverter<SeatCode, String> {

    @Override
    public String convertToDatabaseColumn(SeatCode attribute) {
        return attribute == null ? null : attribute.value();
    }

    @Override
    public SeatCode convertToEntityAttribute(String column) {
        return column == null ? null : SeatCode.of(column);
    }
}
