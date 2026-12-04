package com.huntercodexs.archdemo.mailer.controller;

import com.fasterxml.jackson.databind.SerializationFeature;
import com.huntercodexs.archdemo.mailer.client.UsersClient;
import com.huntercodexs.archdemo.mailer.config.archdemo.AliveController;
import com.huntercodexs.archdemo.mailer.config.archdemo.AliveService;
import com.huntercodexs.archdemo.mailer.config.error.ApiExceptionHandler;
import com.huntercodexs.archdemo.mailer.config.router.RouterClient;
import com.huntercodexs.archdemo.mailer.database.model.MessageEntity;
import com.huntercodexs.archdemo.mailer.database.model.MessageStatus;
import com.huntercodexs.archdemo.mailer.database.repository.MessageRepository;
import com.huntercodexs.archdemo.mailer.dto.UserDto;
import com.huntercodexs.archdemo.mailer.service.MessageService;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.StringHttpMessageConverter;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;

import java.nio.charset.StandardCharsets;
import java.util.*;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Spec 002 (R10 e R1): /messages with the real MessageService and UsersClient over a mocked RouterClient
 * (SERVICE-USERS through the ROUTER), a mocked JavaMailSender (SMTP) and an in-memory repository.
 */
public class MessageFlowTest {

    private static final String PREFIX = "/huntercodexs/arch-demo/service-mailer/api";
    private static final String MESSAGES = PREFIX + "/messages";
    private static final String USER_PATH = "/huntercodexs/arch-demo/service-users/api/users/{id}";
    private static final String LOGIN = "arch-demo:secret";
    private static final String BODY = "{\"userId\":42,\"subject\":\"Seu ingresso\",\"body\":\"Sessao 19h, assento C3\"}";

    private final Map<Long, MessageEntity> table = new TreeMap<>();
    private RouterClient router;
    private MessageRepository repository;
    private JavaMailSender mailSender;
    private MockMvc mvc;

    @Before
    public void setUp() {
        router = mock(RouterClient.class);
        repository = mock(MessageRepository.class);
        mailSender = mock(JavaMailSender.class);
        when(repository.save(any(MessageEntity.class))).thenAnswer(i -> {
            MessageEntity entity = i.getArgument(0);
            if (entity.getId() == null) {
                entity.setId(table.size() + 1L);
            }
            table.put(entity.getId(), entity);
            return entity;
        });
        when(repository.findById(anyLong())).thenAnswer(i -> Optional.ofNullable(table.get(i.<Long>getArgument(0))));
        when(repository.findAllByOrderByIdAsc()).thenAnswer(i -> new ArrayList<>(table.values()));
        when(repository.findByUserIdOrderByIdAsc(anyLong())).thenAnswer(i -> {
            List<MessageEntity> found = new ArrayList<>();
            table.values().stream().filter(m -> m.getUserId().equals(i.getArgument(0))).forEach(found::add);
            return found;
        });

        UsersClient usersClient = new UsersClient();
        ReflectionTestUtils.setField(usersClient, "routerClient", router);
        MessageService service = new MessageService();
        ReflectionTestUtils.setField(service, "repository", repository);
        ReflectionTestUtils.setField(service, "usersClient", usersClient);
        ReflectionTestUtils.setField(service, "mailSender", mailSender);
        ReflectionTestUtils.setField(service, "from", "no-reply@arch-demo.local");
        MessageController controller = new MessageController();
        ReflectionTestUtils.setField(controller, "service", service);

        AliveService aliveService = new AliveService();
        ReflectionTestUtils.setField(aliveService, "basicAuthService", LOGIN);
        AliveController alive = new AliveController();
        ReflectionTestUtils.setField(alive, "aliveService", aliveService);

        mvc = MockMvcBuilders.standaloneSetup(controller, alive)
                .addPlaceholderValue("api.prefix", PREFIX)
                .setControllerAdvice(new ApiExceptionHandler())
                .setMessageConverters(new StringHttpMessageConverter(), new MappingJackson2HttpMessageConverter(
                        Jackson2ObjectMapperBuilder.json().featuresToDisable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS).build()))
                .build();

        user(42L, "maria@example.com");
    }

    private void user(Long id, String email) {
        UserDto user = new UserDto();
        user.setId(id);
        user.setName("Maria");
        user.setEmail(email);
        when(router.exchange(eq(HttpMethod.GET), eq(USER_PATH), isNull(), eq(UserDto.class), any()))
                .thenReturn(ResponseEntity.ok(user));
    }

    private void usersFail(RuntimeException error) {
        when(router.exchange(eq(HttpMethod.GET), eq(USER_PATH), isNull(), eq(UserDto.class), any())).thenThrow(error);
    }

    private static HttpClientErrorException clientError(HttpStatus status, String body) {
        return new HttpClientErrorException(status, status.getReasonPhrase(), body.getBytes(StandardCharsets.UTF_8),
                StandardCharsets.UTF_8);
    }

    private ResultActions send(String json) throws Exception {
        return mvc.perform(post(MESSAGES).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private static ResultActions error(ResultActions result, int status, int code) throws Exception {
        return result.andExpect(status().is(status)).andExpect(jsonPath("$.errorCode").value(code));
    }

    /* ---------- send ---------- */

    @Test
    public void sendsToTheEmailOfTheUserAndRecordsItAsSent() throws Exception {
        send(BODY)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.userId").value(42))
                .andExpect(jsonPath("$.recipient").value("maria@example.com"))
                .andExpect(jsonPath("$.subject").value("Seu ingresso"))
                .andExpect(jsonPath("$.body").value("Sessao 19h, assento C3"))
                .andExpect(jsonPath("$.status").value("SENT"))
                .andExpect(jsonPath("$.errorMessage").doesNotExist())
                .andExpect(jsonPath("$.createdAt").isString())
                .andExpect(jsonPath("$.sentAt").isString());

        verify(router).exchange(HttpMethod.GET, USER_PATH, null, UserDto.class, 42L);
        ArgumentCaptor<SimpleMailMessage> mail = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(mail.capture());
        assertEquals("no-reply@arch-demo.local", mail.getValue().getFrom());
        assertArrayEquals(new String[]{"maria@example.com"}, mail.getValue().getTo());
        assertEquals("Seu ingresso", mail.getValue().getSubject());
        assertEquals("Sessao 19h, assento C3", mail.getValue().getText());
        assertEquals(0, table.get(1L).getSentAt().getNano());
    }

    @Test
    public void sendValidation() throws Exception {
        error(send("{}"), 400, 4000)
                .andExpect(jsonPath("$.message").value("Invalid data, please check the request [body, subject, userId]"));
        error(send("{\"userId\":42,\"subject\":\" \",\"body\":\"x\"}"), 400, 4000)
                .andExpect(jsonPath("$.message", containsString("[subject]")));
        error(send("not-json"), 400, 4000);
        verifyZeroInteractions(router, mailSender);
        assertTrue(table.isEmpty());
    }

    @Test
    public void unknownUser() throws Exception {
        usersFail(clientError(HttpStatus.NOT_FOUND, "{\"errorCode\":2001,\"message\":\"User not found\"}"));
        error(send(BODY), 422, 4002).andExpect(jsonPath("$.message").value("User not found"));

        /*an answer without email is treated as an unknown user too*/
        user(42L, null);
        error(send(BODY), 422, 4002);
        verifyZeroInteractions(mailSender);
        assertTrue(table.isEmpty());
    }

    @Test
    public void routerOrUsersFailureIsABadGateway() throws Exception {
        usersFail(clientError(HttpStatus.NOT_FOUND, "{\"code\":50003,\"message\":\"status service (not found)\"}"));
        error(send(BODY), 502, 4003);
        usersFail(new HttpServerErrorException(HttpStatus.BAD_GATEWAY));
        error(send(BODY), 502, 4003);
        usersFail(new ResourceAccessException("Read timed out"));
        error(send(BODY), 502, 4003).andExpect(jsonPath("$.message").value("SERVICE-USERS request failed"));
        verifyZeroInteractions(mailSender);
        assertTrue(table.isEmpty());
    }

    @Test
    public void smtpFailureIsRecordedAndAnsweredAsBadGateway() throws Exception {
        doThrow(new MailSendException("Mail server connection failed")).when(mailSender).send(any(SimpleMailMessage.class));
        error(send(BODY), 502, 4004)
                .andExpect(jsonPath("$.message").value("Email could not be sent (SMTP failure) - message id 1"));

        MessageEntity failed = table.get(1L);
        assertEquals(MessageStatus.FAILED, failed.getStatus());
        assertEquals("Mail server connection failed", failed.getErrorMessage());
        assertNull(failed.getSentAt());

        mvc.perform(get(MESSAGES + "/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("FAILED"))
                .andExpect(jsonPath("$.errorMessage").value("Mail server connection failed"))
                .andExpect(jsonPath("$.sentAt").doesNotExist());
    }

    @Test
    public void longSmtpErrorIsTruncatedInTheHistory() throws Exception {
        char[] longMessage = new char[800];
        Arrays.fill(longMessage, 'x');
        doThrow(new MailAuthenticationException(new String(longMessage))).when(mailSender).send(any(SimpleMailMessage.class));
        error(send(BODY), 502, 4004);
        assertEquals(500, table.get(1L).getErrorMessage().length());
    }

    /*Current behavior (BACKLOG, spec 002 fase 0): a failure that is not a MailException is not recorded*/
    @Test
    public void nonMailFailureIsUnknownWithoutHistory() throws Exception {
        doThrow(new IllegalStateException("unexpected")).when(mailSender).send(any(SimpleMailMessage.class));
        error(send(BODY), 500, 4099).andExpect(jsonPath("$.message").value("Unknown error"));
        assertTrue(table.isEmpty());
    }

    /* ---------- read ---------- */

    @Test
    public void listAllOrByUserAndGetOne() throws Exception {
        send(BODY).andExpect(status().isCreated());
        user(7L, "joao@example.com");
        send(BODY.replace("42", "7")).andExpect(status().isCreated());

        mvc.perform(get(MESSAGES)).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(2)));
        mvc.perform(get(MESSAGES).param("userId", "7"))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].recipient").value("joao@example.com"));
        mvc.perform(get(MESSAGES).param("userId", "99")).andExpect(jsonPath("$", hasSize(0)));
        error(mvc.perform(get(MESSAGES).param("userId", "x")), 400, 4000);

        mvc.perform(get(MESSAGES + "/2")).andExpect(status().isOk()).andExpect(jsonPath("$.userId").value(7));
        error(mvc.perform(get(MESSAGES + "/99")), 404, 4001).andExpect(jsonPath("$.message").value("Message not found"));
        mvc.perform(get(MESSAGES + "/abc")).andExpect(status().isNotFound());
    }

    /* ---------- generic errors and status check ---------- */

    @Test
    public void messagesCannotBeChangedOrRemoved() throws Exception {
        error(mvc.perform(delete(MESSAGES + "/1")), 405, 405);
        error(mvc.perform(put(MESSAGES + "/1")), 405, 405);
    }

    @Test
    public void unexpectedErrorIsUnknown() throws Exception {
        when(repository.findById(anyLong())).thenThrow(new IllegalStateException("Communications link failure"));
        error(mvc.perform(get(MESSAGES + "/1")), 500, 4099);
    }

    @Test
    public void statusCheck() throws Exception {
        String credential = "Basic " + Base64.getEncoder().encodeToString(LOGIN.getBytes(StandardCharsets.UTF_8));
        for (String path : new String[]{"/messages", "/messages/1"}) {
            mvc.perform(get(PREFIX + path + "/arch-demo-status").header("Authorization", credential))
                    .andExpect(status().isOk())
                    .andExpect(content().string("alive"));
            mvc.perform(get(PREFIX + path + "/arch-demo-status"))
                    .andExpect(status().isOk())
                    .andExpect(content().string(""));
        }
        verifyZeroInteractions(router, repository, mailSender);
    }
}
