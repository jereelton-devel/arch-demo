package com.huntercodexs.archdemo.order.database.converter;

import com.huntercodexs.archdemo.order.domain.OrderKey;

import javax.persistence.AttributeConverter;
import javax.persistence.Converter;

@Converter
public class OrderKeyConverter implements AttributeConverter<OrderKey, String> {

    @Override
    public String convertToDatabaseColumn(OrderKey attribute) {
        return attribute == null ? null : attribute.value();
    }

    @Override
    public OrderKey convertToEntityAttribute(String column) {
        return column == null ? null : OrderKey.of(column);
    }
}
