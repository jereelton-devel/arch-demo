package com.huntercodexs.cinegate.order.database.converter;

import com.huntercodexs.cinegate.order.domain.UserId;

import javax.persistence.AttributeConverter;
import javax.persistence.Converter;

@Converter
public class UserIdConverter implements AttributeConverter<UserId, String> {

    @Override
    public String convertToDatabaseColumn(UserId attribute) {
        return attribute == null ? null : attribute.value();
    }

    @Override
    public UserId convertToEntityAttribute(String column) {
        return column == null ? null : UserId.of(column);
    }
}
