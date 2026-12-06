package com.huntercodexs.cinegate.mailer.dto;

import com.huntercodexs.cinegate.mailer.database.model.MessageStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import java.time.LocalDateTime;

@Getter
@Setter
@ToString
@NoArgsConstructor
@Schema(name = "Message Response")
public class MessageResponseDto {
    private String id;
    private String userId;
    private String recipient;
    private String subject;
    private String body;
    private MessageStatus status;
    private String errorMessage;
    private LocalDateTime createdAt;
    private LocalDateTime sentAt;
}
