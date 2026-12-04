package com.huntercodexs.cinegate.partnersimulator.database.converter;

import com.huntercodexs.cinegate.partnersimulator.domain.ReservationCode;

import javax.persistence.AttributeConverter;
import javax.persistence.Converter;

@Converter
public class ReservationCodeConverter implements AttributeConverter<ReservationCode, String> {

    @Override
    public String convertToDatabaseColumn(ReservationCode attribute) {
        return attribute == null ? null : attribute.value();
    }

    @Override
    public ReservationCode convertToEntityAttribute(String column) {
        return column == null ? null : ReservationCode.of(column);
    }
}
