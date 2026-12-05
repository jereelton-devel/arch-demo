package com.huntercodexs.cinegate.partnersimulator.database.converter;

import com.huntercodexs.cinegate.partnersimulator.domain.TicketTypeCode;

import javax.persistence.AttributeConverter;
import javax.persistence.Converter;

@Converter
public class TicketTypeCodeConverter implements AttributeConverter<TicketTypeCode, String> {

    @Override
    public String convertToDatabaseColumn(TicketTypeCode attribute) {
        return attribute == null ? null : attribute.value();
    }

    @Override
    public TicketTypeCode convertToEntityAttribute(String column) {
        return column == null ? null : TicketTypeCode.of(column);
    }
}
