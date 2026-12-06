package com.huntercodexs.cinegate.invoice.database.converter;

import com.huntercodexs.cinegate.invoice.domain.OrderId;

import javax.persistence.AttributeConverter;
import javax.persistence.Converter;

@Converter
public class OrderIdConverter implements AttributeConverter<OrderId, String> {

    @Override
    public String convertToDatabaseColumn(OrderId attribute) {
        return attribute == null ? null : attribute.value();
    }

    @Override
    public OrderId convertToEntityAttribute(String column) {
        return column == null ? null : OrderId.of(column);
    }
}
