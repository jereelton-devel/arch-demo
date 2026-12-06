package com.huntercodexs.cinegate.order.client;

import com.huntercodexs.cinegate.order.config.error.ApiException;
import com.huntercodexs.cinegate.order.config.router.RouterClient;
import com.huntercodexs.cinegate.order.domain.UserId;
import com.huntercodexs.cinegate.order.dto.sales.UserCallResponseDto;
import org.junit.Before;
import org.junit.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;

import java.nio.charset.StandardCharsets;
import java.util.Optional;

import static com.huntercodexs.cinegate.order.OrderFixtures.uuid;
import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/** Spec 016: masked summary of the user and the invoice identity (internal route, internal account). */
public class UsersClientTest {

    private UsersClient client;
    private RouterClient routerClient;

    @Before
    public void setUp() {
        routerClient = mock(RouterClient.class);
        client = new UsersClient();
        client.routerClient = routerClient;
    }

    private static HttpClientErrorException error(HttpStatus status, int errorCode) {
        String body = "{\"errorCode\":" + errorCode + ",\"message\":\"m\"}";
        return new HttpClientErrorException(status, status.getReasonPhrase(), new HttpHeaders(),
                body.getBytes(StandardCharsets.UTF_8), StandardCharsets.UTF_8);
    }

    private static int code(Runnable call) {
        try {
            call.run();
            fail();
            return 0;
        } catch (ApiException e) {
            return e.getErrorCode();
        }
    }

    @Test
    public void summaryWithMaskedCpf() {
        UserCallResponseDto user = new UserCallResponseDto();
        user.setName("Maria");
        user.setDocument("***.982.247-**");
        when(routerClient.exchange(eq(HttpMethod.GET), eq(UsersClient.USER_PATH), any(), eq(UserCallResponseDto.class),
                eq(uuid(7)))).thenReturn(ResponseEntity.ok(user));
        assertEquals("***.982.247-**", client.summary(UserId.of(uuid(7))).getDocument());
        assertFalse(user.toString().contains("982"));
    }

    @Test
    public void summaryErrors() {
        when(routerClient.exchange(eq(HttpMethod.GET), eq(UsersClient.USER_PATH), any(), eq(UserCallResponseDto.class),
                eq(uuid(7)))).thenThrow(error(HttpStatus.NOT_FOUND, 2001))
                .thenThrow(new HttpServerErrorException(HttpStatus.BAD_GATEWAY))
                .thenThrow(new ResourceAccessException("down"))
                .thenReturn(ResponseEntity.ok().build());
        assertEquals(5002, code(() -> client.summary(UserId.of(uuid(7)))));
        assertEquals(5008, code(() -> client.summary(UserId.of(uuid(7)))));
        assertEquals(5008, code(() -> client.summary(UserId.of(uuid(7)))));
        assertEquals(5008, code(() -> client.summary(UserId.of(uuid(7)))));
    }
}
