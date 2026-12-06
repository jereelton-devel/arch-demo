package com.huntercodexs.cinegate.order.database.converter;

import com.huntercodexs.cinegate.order.domain.PartnerId;

import javax.persistence.AttributeConverter;
import javax.persistence.Converter;

@Converter
public class PartnerIdConverter implements AttributeConverter<PartnerId, String> {

    @Override
    public String convertToDatabaseColumn(PartnerId attribute) {
        return attribute == null ? null : attribute.value();
    }

    @Override
    public PartnerId convertToEntityAttribute(String column) {
        return column == null ? null : PartnerId.of(column);
    }
}
