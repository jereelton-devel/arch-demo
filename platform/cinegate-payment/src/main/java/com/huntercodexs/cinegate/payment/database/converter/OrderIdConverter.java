package com.huntercodexs.cinegate.payment.database.converter;

import com.huntercodexs.cinegate.payment.domain.OrderId;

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
