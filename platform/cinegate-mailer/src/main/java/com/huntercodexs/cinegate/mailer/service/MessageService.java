package com.huntercodexs.cinegate.mailer.service;

import com.huntercodexs.cinegate.mailer.domain.PublicId;
import com.huntercodexs.cinegate.mailer.client.UsersClient;
import com.huntercodexs.cinegate.mailer.config.error.ApiError;
import com.huntercodexs.cinegate.mailer.config.error.ApiException;
import com.huntercodexs.cinegate.mailer.database.model.MessageEntity;
import com.huntercodexs.cinegate.mailer.database.model.MessageStatus;
import com.huntercodexs.cinegate.mailer.database.repository.MessageRepository;
import com.huntercodexs.cinegate.mailer.dto.MessageRecipient;
import com.huntercodexs.cinegate.mailer.dto.MessageRequestDto;
import com.huntercodexs.cinegate.mailer.dto.MessageResponseDto;
import com.huntercodexs.cinegate.mailer.dto.UserDto;
import com.huntercodexs.cinegate.mailer.mapper.MessageMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
public class MessageService {

    @Autowired
    MessageRepository repository;

    @Autowired
    UsersClient usersClient;

    @Autowired
    JavaMailSender mailSender;

    @Value("${service.mail.from}")
    String from;

    /**
     * Sends the email synchronously and records it (SENT or FAILED). A failed send is kept in the history and
     * reported to the client as 502.
     */
    public MessageResponseDto send(MessageRequestDto request) {
        UserDto user = usersClient.getUser(request.getUserId());
        String recipient = recipientOf(user, request.getRecipient());

        MessageEntity entity = new MessageEntity();
        entity.setUserId(user.getId());
        entity.setRecipient(recipient);
        entity.setSubject(request.getSubject());
        entity.setBody(request.getBody());
        entity.setCreatedAt(LocalDateTime.now(ZoneOffset.UTC).withNano(0));

        try {
            SimpleMailMessage mail = new SimpleMailMessage();
            mail.setFrom(from);
            mail.setTo(recipient);
            mail.setSubject(request.getSubject());
            mail.setText(request.getBody());
            mailSender.send(mail);
            entity.setStatus(MessageStatus.SENT);
            entity.setSentAt(LocalDateTime.now(ZoneOffset.UTC).withNano(0));
        } catch (RuntimeException e) {
            /*spec 018, R1: any send failure (not only MailException) is kept in the history*/
            log.error("Email to user " + user.getId() + " failed: " + e.getMessage());
            entity.setStatus(MessageStatus.FAILED);
            entity.setErrorMessage(truncate(e.getMessage(), 500));
        }

        MessageEntity saved = repository.save(entity);
        if (saved.getStatus() == MessageStatus.FAILED) {
            throw new ApiException(ApiError.MAIL_SEND_FAIL,
                    ApiError.MAIL_SEND_FAIL.getMessage() + " - message id " + saved.getPublicId());
        }
        return MessageMapper.toResponse(saved);
    }

    /*spec 017: the address is always resolved in CINEGATE-USERS by the userId*/
    private static String recipientOf(UserDto user, MessageRecipient recipient) {
        if (recipient != MessageRecipient.PENDING_EMAIL) {
            return user.getEmail();
        }
        if (user.getPendingEmail() == null || user.getPendingEmail().trim().isEmpty()) {
            throw new ApiException(ApiError.NO_PENDING_EMAIL);
        }
        return user.getPendingEmail();
    }

    public List<MessageResponseDto> list(String userId) {
        if (userId != null && !PublicId.isValid(userId)) {
            throw new ApiException(ApiError.INVALID_DATA);
        }
        List<MessageEntity> entities = userId == null
                ? repository.findAllByOrderByIdAsc()
                : repository.findByUserIdOrderByIdAsc(userId);
        return entities.stream().map(MessageMapper::toResponse).collect(Collectors.toList());
    }

    public MessageResponseDto get(String id) {
        return MessageMapper.toResponse(
                repository.findByPublicId(id).orElseThrow(() -> new ApiException(ApiError.MESSAGE_NOT_FOUND)));
    }

    private static String truncate(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() <= max ? value : value.substring(0, max);
    }
}
