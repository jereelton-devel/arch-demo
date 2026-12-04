package com.huntercodexs.archdemo.invoice.database.converter;

import com.huntercodexs.archdemo.invoice.domain.InvoiceNumber;

import javax.persistence.AttributeConverter;
import javax.persistence.Converter;

@Converter
public class InvoiceNumberConverter implements AttributeConverter<InvoiceNumber, String> {

    @Override
    public String convertToDatabaseColumn(InvoiceNumber attribute) {
        return attribute == null ? null : attribute.value();
    }

    @Override
    public InvoiceNumber convertToEntityAttribute(String column) {
        return column == null ? null : InvoiceNumber.of(column);
    }
}
