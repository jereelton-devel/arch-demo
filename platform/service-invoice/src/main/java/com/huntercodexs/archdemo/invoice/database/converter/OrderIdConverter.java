package com.huntercodexs.archdemo.invoice.database.converter;

import com.huntercodexs.archdemo.invoice.domain.OrderId;

import javax.persistence.AttributeConverter;
import javax.persistence.Converter;

@Converter
public class OrderIdConverter implements AttributeConverter<OrderId, Long> {

    @Override
    public Long convertToDatabaseColumn(OrderId attribute) {
        return attribute == null ? null : attribute.value();
    }

    @Override
    public OrderId convertToEntityAttribute(Long column) {
        return column == null ? null : OrderId.of(column);
    }
}
