package com.huntercodexs.cinegate.order.database.converter;

import com.huntercodexs.cinegate.order.domain.PaymentId;

import javax.persistence.AttributeConverter;
import javax.persistence.Converter;

@Converter
public class PaymentIdConverter implements AttributeConverter<PaymentId, Long> {

    @Override
    public Long convertToDatabaseColumn(PaymentId attribute) {
        return attribute == null ? null : attribute.value();
    }

    @Override
    public PaymentId convertToEntityAttribute(Long column) {
        return column == null ? null : PaymentId.of(column);
    }
}
