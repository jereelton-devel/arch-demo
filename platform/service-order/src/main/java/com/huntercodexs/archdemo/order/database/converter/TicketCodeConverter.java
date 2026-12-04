package com.huntercodexs.archdemo.order.database.converter;

import com.huntercodexs.archdemo.order.domain.TicketCode;

import javax.persistence.AttributeConverter;
import javax.persistence.Converter;

@Converter
public class TicketCodeConverter implements AttributeConverter<TicketCode, String> {

    @Override
    public String convertToDatabaseColumn(TicketCode attribute) {
        return attribute == null ? null : attribute.value();
    }

    @Override
    public TicketCode convertToEntityAttribute(String column) {
        return column == null ? null : TicketCode.of(column);
    }
}
