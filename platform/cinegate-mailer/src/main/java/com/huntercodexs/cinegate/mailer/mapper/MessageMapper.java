package com.huntercodexs.cinegate.mailer.mapper;

import com.huntercodexs.cinegate.mailer.database.model.MessageEntity;
import com.huntercodexs.cinegate.mailer.dto.MessageResponseDto;

public final class MessageMapper {

    private MessageMapper() {
    }

    public static MessageResponseDto toResponse(MessageEntity entity) {
        MessageResponseDto response = new MessageResponseDto();
        response.setId(entity.getPublicId());
        response.setUserId(entity.getUserId());
        response.setRecipient(entity.getRecipient());
        response.setSubject(entity.getSubject());
        response.setBody(entity.getBody());
        response.setStatus(entity.getStatus());
        response.setErrorMessage(entity.getErrorMessage());
        response.setCreatedAt(entity.getCreatedAt());
        response.setSentAt(entity.getSentAt());
        return response;
    }
}
