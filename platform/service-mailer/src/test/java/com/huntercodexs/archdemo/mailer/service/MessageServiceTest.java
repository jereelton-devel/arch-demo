package com.huntercodexs.archdemo.mailer.service;

import com.huntercodexs.archdemo.mailer.client.UsersClient;
import com.huntercodexs.archdemo.mailer.config.error.ApiException;
import com.huntercodexs.archdemo.mailer.database.model.MessageEntity;
import com.huntercodexs.archdemo.mailer.database.model.MessageStatus;
import com.huntercodexs.archdemo.mailer.database.repository.MessageRepository;
import com.huntercodexs.archdemo.mailer.dto.MessageRequestDto;
import com.huntercodexs.archdemo.mailer.dto.MessageResponseDto;
import com.huntercodexs.archdemo.mailer.dto.UserDto;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

public class MessageServiceTest {

    private MessageService service;
    private MessageRepository repository;
    private JavaMailSender mailSender;

    @Before
    public void setUp() {
        repository = mock(MessageRepository.class);
        mailSender = mock(JavaMailSender.class);
        UsersClient usersClient = mock(UsersClient.class);
        UserDto user = new UserDto();
        user.setId(1L);
        user.setEmail("maria@example.com");
        when(usersClient.getUser(1L)).thenReturn(user);
        when(repository.save(any(MessageEntity.class))).thenAnswer(invocation -> {
            MessageEntity entity = invocation.getArgument(0);
            entity.setId(7L);
            return entity;
        });
        service = new MessageService();
        service.repository = repository;
        service.usersClient = usersClient;
        service.mailSender = mailSender;
        service.from = "no-reply@arch-demo.local";
    }

    private static MessageRequestDto request() {
        MessageRequestDto request = new MessageRequestDto();
        request.setUserId(1L);
        request.setSubject("Bem-vindo(a)!");
        request.setBody("Seu cadastro foi realizado com sucesso.");
        return request;
    }

    @Test
    public void sendsToTheRegisteredEmail() {
        MessageResponseDto response = service.send(request());

        ArgumentCaptor<SimpleMailMessage> mail = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(mail.capture());
        assertArrayEquals(new String[]{"maria@example.com"}, mail.getValue().getTo());
        assertEquals("no-reply@arch-demo.local", mail.getValue().getFrom());
        assertEquals(MessageStatus.SENT, response.getStatus());
        assertEquals("maria@example.com", response.getRecipient());
        assertNotNull(response.getSentAt());
    }

    @Test
    public void smtpFailureIsRecordedAndReported() {
        doThrow(new MailSendException("connection refused")).when(mailSender).send(any(SimpleMailMessage.class));
        try {
            service.send(request());
            fail();
        } catch (ApiException e) {
            assertEquals(4004, e.getErrorCode());
        }
        ArgumentCaptor<MessageEntity> saved = ArgumentCaptor.forClass(MessageEntity.class);
        verify(repository).save(saved.capture());
        assertEquals(MessageStatus.FAILED, saved.getValue().getStatus());
        assertEquals("connection refused", saved.getValue().getErrorMessage());
    }
}
