package com.huntercodexs.archdemo.mailer.mapper;

import com.huntercodexs.archdemo.mailer.database.model.MessageEntity;
import com.huntercodexs.archdemo.mailer.dto.MessageResponseDto;

public final class MessageMapper {

    private MessageMapper() {
    }

    public static MessageResponseDto toResponse(MessageEntity entity) {
        MessageResponseDto response = new MessageResponseDto();
        response.setId(entity.getId());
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
