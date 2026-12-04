package com.huntercodexs.archdemo.order.database.converter;

import com.huntercodexs.archdemo.order.domain.UserId;

import javax.persistence.AttributeConverter;
import javax.persistence.Converter;

@Converter
public class UserIdConverter implements AttributeConverter<UserId, Long> {

    @Override
    public Long convertToDatabaseColumn(UserId attribute) {
        return attribute == null ? null : attribute.value();
    }

    @Override
    public UserId convertToEntityAttribute(Long column) {
        return column == null ? null : UserId.of(column);
    }
}
