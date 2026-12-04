package com.huntercodexs.cinegate.order.database.converter;

import com.huntercodexs.cinegate.order.domain.ShowtimeId;

import javax.persistence.AttributeConverter;
import javax.persistence.Converter;

@Converter
public class ShowtimeIdConverter implements AttributeConverter<ShowtimeId, String> {

    @Override
    public String convertToDatabaseColumn(ShowtimeId attribute) {
        return attribute == null ? null : attribute.value();
    }

    @Override
    public ShowtimeId convertToEntityAttribute(String column) {
        return column == null ? null : ShowtimeId.of(column);
    }
}
