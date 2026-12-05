package com.huntercodexs.cinegate.partnerintegration.database.converter;

import com.huntercodexs.cinegate.partnerintegration.domain.BaseUrl;

import javax.persistence.AttributeConverter;
import javax.persistence.Converter;

@Converter
public class BaseUrlConverter implements AttributeConverter<BaseUrl, String> {

    @Override
    public String convertToDatabaseColumn(BaseUrl attribute) {
        return attribute == null ? null : attribute.value();
    }

    @Override
    public BaseUrl convertToEntityAttribute(String column) {
        return column == null ? null : BaseUrl.of(column);
    }
}
