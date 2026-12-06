package com.huntercodexs.cinegate.order.database.converter;

import com.huntercodexs.cinegate.order.domain.ChargeId;

import javax.persistence.AttributeConverter;
import javax.persistence.Converter;

@Converter
public class ChargeIdConverter implements AttributeConverter<ChargeId, String> {

    @Override
    public String convertToDatabaseColumn(ChargeId attribute) {
        return attribute == null ? null : attribute.value();
    }

    @Override
    public ChargeId convertToEntityAttribute(String column) {
        return column == null ? null : ChargeId.of(column);
    }
}
