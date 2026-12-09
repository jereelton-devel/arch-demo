package com.huntercodexs.cinegate.mailer.controller;

import com.fasterxml.jackson.databind.SerializationFeature;
import com.huntercodexs.cinegate.mailer.client.UsersClient;
import com.huntercodexs.cinegate.mailer.config.cinegate.AliveController;
import com.huntercodexs.cinegate.mailer.config.cinegate.AliveService;
import com.huntercodexs.cinegate.mailer.config.error.ApiExceptionHandler;
import com.huntercodexs.cinegate.mailer.config.router.RouterClient;
import com.huntercodexs.cinegate.mailer.database.model.MessageEntity;
import com.huntercodexs.cinegate.mailer.database.model.MessageStatus;
import com.huntercodexs.cinegate.mailer.database.repository.MessageRepository;
import com.huntercodexs.cinegate.mailer.dto.UserDto;
import com.huntercodexs.cinegate.mailer.service.MessageService;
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
 * (CINEGATE-USERS through the ROUTER), a mocked JavaMailSender (SMTP) and an in-memory repository.
 */
public class MessageFlowTest {

    private static final String PREFIX = "/huntercodexs/api/v1/cinegate";
    private static final String MESSAGES = PREFIX + "/messages";
    private static final String USER_PATH = "/huntercodexs/api/v1/cinegate/users/{id}";
    private static final String LOGIN = "cinegate:secret";
    private static final String BODY = "{\"userId\":\"00000000-0000-4000-8000-000000000042\",\"subject\":\"Seu ingresso\",\"body\":\"Sessao 19h, assento C3\"}";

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
        when(repository.findByPublicId(anyString())).thenAnswer(i -> table.values().stream()
                .filter(m -> m.getPublicId().equals(i.getArgument(0))).findFirst());
        when(repository.findAllByOrderByIdAsc()).thenAnswer(i -> new ArrayList<>(table.values()));
        when(repository.findByUserIdOrderByIdAsc(anyString())).thenAnswer(i -> {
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
        ReflectionTestUtils.setField(service, "from", "no-reply@cinegate.local");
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

        user("00000000-0000-4000-8000-000000000042", "maria@example.com");
    }

    /*public id (spec 025) of the message stored with the internal id; a fixed UUID when there is none*/
    private String messageId(long internalId) {
        MessageEntity entity = table.get(internalId);
        return entity == null ? "00000000-0000-4000-8000-000000000099" : entity.getPublicId();
    }

    private void user(String id, String email) {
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
                .andExpect(jsonPath("$.id").value(messageId(1)))
                .andExpect(jsonPath("$.userId").value("00000000-0000-4000-8000-000000000042"))
                .andExpect(jsonPath("$.recipient").value("maria@example.com"))
                .andExpect(jsonPath("$.subject").value("Seu ingresso"))
                .andExpect(jsonPath("$.body").value("Sessao 19h, assento C3"))
                .andExpect(jsonPath("$.status").value("SENT"))
                .andExpect(jsonPath("$.errorMessage").doesNotExist())
                .andExpect(jsonPath("$.createdAt").isString())
                .andExpect(jsonPath("$.sentAt").isString());

        verify(router).exchange(HttpMethod.GET, USER_PATH, null, UserDto.class, "00000000-0000-4000-8000-000000000042");
        ArgumentCaptor<SimpleMailMessage> mail = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(mail.capture());
        assertEquals("no-reply@cinegate.local", mail.getValue().getFrom());
        assertArrayEquals(new String[]{"maria@example.com"}, mail.getValue().getTo());
        assertEquals("Seu ingresso", mail.getValue().getSubject());
        assertEquals("Sessao 19h, assento C3", mail.getValue().getText());
        assertEquals(0, table.get(1L).getSentAt().getNano());
    }

    @Test
    public void sendValidation() throws Exception {
        error(send("{}"), 400, 4000)
                .andExpect(jsonPath("$.message").value("Invalid data, please check the request [body, subject, userId]"));
        error(send("{\"userId\":\"00000000-0000-4000-8000-000000000042\",\"subject\":\" \",\"body\":\"x\"}"), 400, 4000)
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
        user("00000000-0000-4000-8000-000000000042", null);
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
        error(send(BODY), 502, 4003).andExpect(jsonPath("$.message").value("CINEGATE-USERS request failed"));
        verifyZeroInteractions(mailSender);
        assertTrue(table.isEmpty());
    }

    @Test
    public void smtpFailureIsRecordedAndAnsweredAsBadGateway() throws Exception {
        doThrow(new MailSendException("Mail server connection failed")).when(mailSender).send(any(SimpleMailMessage.class));
        error(send(BODY), 502, 4004)
                .andExpect(jsonPath("$.message").value("Email could not be sent (SMTP failure) - message id " + messageId(1)));

        MessageEntity failed = table.get(1L);
        assertEquals(MessageStatus.FAILED, failed.getStatus());
        assertEquals("Mail server connection failed", failed.getErrorMessage());
        assertNull(failed.getSentAt());

        mvc.perform(get(MESSAGES + "/" + messageId(1)))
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

    /*spec 018, R1 (was 500/4099 without history): a failure that is not a MailException is recorded too*/
    @Test
    public void nonMailFailureIsRecordedAndAnsweredAsBadGateway() throws Exception {
        doThrow(new IllegalStateException("unexpected")).when(mailSender).send(any(SimpleMailMessage.class));
        error(send(BODY), 502, 4004)
                .andExpect(jsonPath("$.message").value("Email could not be sent (SMTP failure) - message id " + messageId(1)));
        MessageEntity failed = table.get(1L);
        assertEquals(MessageStatus.FAILED, failed.getStatus());
        assertEquals("unexpected", failed.getErrorMessage());
        assertNull(failed.getSentAt());
    }

    /* ---------- read ---------- */

    @Test
    public void listAllOrByUserAndGetOne() throws Exception {
        send(BODY).andExpect(status().isCreated());
        user("00000000-0000-4000-8000-000000000007", "joao@example.com");
        send(BODY.replace("00000000-0000-4000-8000-000000000042", "00000000-0000-4000-8000-000000000007")).andExpect(status().isCreated());

        mvc.perform(get(MESSAGES)).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(2)));
        mvc.perform(get(MESSAGES).param("userId", "00000000-0000-4000-8000-000000000007"))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].recipient").value("joao@example.com"));
        mvc.perform(get(MESSAGES).param("userId", "00000000-0000-4000-8000-000000000099")).andExpect(jsonPath("$", hasSize(0)));
        error(mvc.perform(get(MESSAGES).param("userId", "x")), 400, 4000);

        mvc.perform(get(MESSAGES + "/" + table.get(2L).getPublicId())).andExpect(status().isOk()).andExpect(jsonPath("$.userId").value("00000000-0000-4000-8000-000000000007"));
        error(mvc.perform(get(MESSAGES + "/00000000-0000-4000-8000-000000000099")), 404, 4001).andExpect(jsonPath("$.message").value("Message not found"));
        mvc.perform(get(MESSAGES + "/abc")).andExpect(status().isNotFound());
    }

    /* ---------- generic errors and status check ---------- */

    @Test
    public void messagesCannotBeChangedOrRemoved() throws Exception {
        error(mvc.perform(delete(MESSAGES + "/" + messageId(1))), 405, 405);
        error(mvc.perform(put(MESSAGES + "/" + messageId(1))), 405, 405);
    }

    @Test
    public void unexpectedErrorIsUnknown() throws Exception {
        when(repository.findByPublicId(anyString())).thenThrow(new IllegalStateException("Communications link failure"));
        error(mvc.perform(get(MESSAGES + "/" + messageId(1))), 500, 4099);
    }

    @Test
    public void statusCheck() throws Exception {
        String credential = "Basic " + Base64.getEncoder().encodeToString(LOGIN.getBytes(StandardCharsets.UTF_8));
        for (String path : new String[]{"/messages", "/messages/00000000-0000-4000-8000-000000000099"}) {
            mvc.perform(get(PREFIX + path + "/cinegate-status").header("Authorization", credential))
                    .andExpect(status().isOk())
                    .andExpect(content().string("alive"));
            mvc.perform(get(PREFIX + path + "/cinegate-status"))
                    .andExpect(status().isOk())
                    .andExpect(content().string(""));
        }
        verifyZeroInteractions(router, repository, mailSender);
    }

    /* ---------- spec 017: recipient ---------- */

    private void userWithPending(String pendingEmail) {
        UserDto user = new UserDto();
        user.setId("00000000-0000-4000-8000-000000000042");
        user.setName("Maria");
        user.setEmail("maria@example.com");
        user.setPendingEmail(pendingEmail);
        when(router.exchange(eq(HttpMethod.GET), eq(USER_PATH), isNull(), eq(UserDto.class), any()))
                .thenReturn(ResponseEntity.ok(user));
    }

    private static String withRecipient(String recipient) {
        return BODY.replace("}", ",\"recipient\":\"" + recipient + "\"}");
    }

    @Test
    public void sendsToThePendingEmailResolvedInUsers() throws Exception {
        userWithPending("maria.nova@example.com");
        send(withRecipient("PENDING_EMAIL"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.recipient").value("maria.nova@example.com"));
        ArgumentCaptor<SimpleMailMessage> mail = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(mail.capture());
        assertArrayEquals(new String[]{"maria.nova@example.com"}, mail.getValue().getTo());
    }

    @Test
    public void accountEmailIsTheDefaultEvenWithAPendingOne() throws Exception {
        userWithPending("maria.nova@example.com");
        send(withRecipient("ACCOUNT_EMAIL")).andExpect(jsonPath("$.recipient").value("maria@example.com"));
        send(BODY).andExpect(jsonPath("$.recipient").value("maria@example.com"));
    }

    @Test
    public void pendingEmailMissing() throws Exception {
        userWithPending(null);
        error(send(withRecipient("PENDING_EMAIL")), 422, 4005);
        verifyZeroInteractions(mailSender);
        assertTrue(table.isEmpty());
    }

    @Test
    public void unknownRecipientIsInvalidData() throws Exception {
        error(send(withRecipient("ANY_ADDRESS@evil.example")), 400, 4000);
        verifyZeroInteractions(mailSender);
    }
}
