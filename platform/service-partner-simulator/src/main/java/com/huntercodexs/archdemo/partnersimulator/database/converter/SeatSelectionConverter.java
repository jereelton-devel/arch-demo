package com.huntercodexs.archdemo.partnersimulator.database.converter;

import com.huntercodexs.archdemo.partnersimulator.domain.SeatSelection;

import javax.persistence.AttributeConverter;
import javax.persistence.Converter;

@Converter
public class SeatSelectionConverter implements AttributeConverter<SeatSelection, String> {

    @Override
    public String convertToDatabaseColumn(SeatSelection attribute) {
        return attribute == null ? null : attribute.asText();
    }

    @Override
    public SeatSelection convertToEntityAttribute(String column) {
        return column == null ? null : SeatSelection.parse(column);
    }
}
