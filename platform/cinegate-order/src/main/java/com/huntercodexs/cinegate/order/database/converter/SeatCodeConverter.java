package com.huntercodexs.cinegate.order.database.converter;

import com.huntercodexs.cinegate.order.domain.SeatCode;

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
