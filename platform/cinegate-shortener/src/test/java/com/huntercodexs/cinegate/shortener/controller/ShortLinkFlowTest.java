package com.huntercodexs.cinegate.shortener.controller;

import com.fasterxml.jackson.databind.SerializationFeature;
import com.huntercodexs.cinegate.shortener.ShortLinkFixtures;
import com.huntercodexs.cinegate.shortener.config.cinegate.AliveController;
import com.huntercodexs.cinegate.shortener.config.cinegate.AliveService;
import com.huntercodexs.cinegate.shortener.config.error.ApiExceptionHandler;
import com.jayway.jsonpath.JsonPath;
import org.hamcrest.Description;
import org.hamcrest.Matcher;
import org.hamcrest.TypeSafeMatcher;
import org.junit.Before;
import org.junit.Test;
import org.springframework.http.MediaType;
import org.springframework.http.converter.StringHttpMessageConverter;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.junit.Assert.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.head;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/*HTTP contract of the short links (spec 041): internal creation, public redirect and status check, all controllers loaded*/
public class ShortLinkFlowTest {

    private static final String API = "/huntercodexs/api/v1/cinegate/internal/short-links";
    private static final String TARGET = "http://localhost:4200/account/verify?token=abc_DEF-123";
    private static final String LOGIN = "cinegate:1234567890-1111-2222-3411111-000001";

    private ShortLinkFixtures f;
    private MockMvc mvc;

    /*Hamcrest 1.3 has no matchesPattern*/
    private static Matcher<String> matchesPattern(String regex) {
        return new TypeSafeMatcher<String>() {
            @Override
            protected boolean matchesSafely(String value) {
                return value.matches(regex);
            }

            @Override
            public void describeTo(Description description) {
                description.appendText("a string matching " + regex);
            }
        };
    }

    @Before
    public void setUp() {
        f = new ShortLinkFixtures();
        AliveService aliveService = new AliveService();
        ReflectionTestUtils.setField(aliveService, "basicAuthService", LOGIN);
        AliveController aliveController = new AliveController();
        ReflectionTestUtils.setField(aliveController, "aliveService", aliveService);
        mvc = MockMvcBuilders.standaloneSetup(new ShortLinkController(f.service),
                        new RedirectController(f.service, ShortLinkFixtures.EXPIRED), aliveController)
                .addPlaceholderValue("api.prefix", "/huntercodexs/api/v1/cinegate")
                .setControllerAdvice(new ApiExceptionHandler())
                .setMessageConverters(new StringHttpMessageConverter(StandardCharsets.UTF_8),
                        new MappingJackson2HttpMessageConverter(Jackson2ObjectMapperBuilder.json()
                                .featuresToDisable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS).build()))
                .build();
    }

    private ResultActions create(String json) throws Exception {
        return mvc.perform(post(API).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private String createCode(String target, long ttl) throws Exception {
        String body = create("{\"targetUrl\":\"" + target + "\",\"ttlSeconds\":" + ttl + "}")
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.code");
    }

    @Test
    public void createsAndOpensAShortLink() throws Exception {
        create("{\"targetUrl\":\"" + TARGET + "\",\"ttlSeconds\":86400}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value(matchesPattern("[0-9A-Za-z]{12}")))
                .andExpect(jsonPath("$.shortUrl").value(matchesPattern("http://localhost:33001/s/[0-9A-Za-z]{12}")))
                .andExpect(jsonPath("$.expiresAt").value("2026-12-10T12:00:00"))
                .andExpect(jsonPath("$.targetUrl").doesNotExist())
                .andExpect(jsonPath("$.id").doesNotExist());
        String code = f.table.keySet().iterator().next();

        mvc.perform(get("/s/" + code))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", TARGET))
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(header().string("Referrer-Policy", "no-referrer"));
        mvc.perform(get("/s/" + code)).andExpect(header().string("Location", TARGET));
        assertEquals(2, f.table.get(code).getClickCount());
    }

    @Test
    public void headAnswersTheSameWithoutCountingTheClick() throws Exception {
        String code = createCode(TARGET, 3600);
        mvc.perform(head("/s/" + code))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", TARGET))
                .andExpect(header().string("Cache-Control", "no-store"));
        assertEquals(0, f.table.get(code).getClickCount());
    }

    @Test
    public void expiredUnknownOrMalformedCodeGoesToTheExpiredScreen() throws Exception {
        String code = createCode(TARGET, 3600);
        f.at(ShortLinkFixtures.NOW.plusSeconds(3600));
        mvc = MockMvcBuilders.standaloneSetup(new RedirectController(f.service, ShortLinkFixtures.EXPIRED)).build();

        for (String path : new String[]{"/s/" + code, "/s/ZZZZZZZZZZZZ", "/s/short", "/s/" + code + "x", "/s/",
                "/s/" + code + "/more"}) {
            mvc.perform(get(path))
                    .andExpect(status().isFound())
                    .andExpect(header().string("Location", ShortLinkFixtures.EXPIRED))
                    .andExpect(header().string("Cache-Control", "no-store"));
        }
        assertEquals(0, f.table.get(code).getClickCount());
    }

    @Test
    public void onlyGetAndHeadOpenALink() throws Exception {
        String code = createCode(TARGET, 3600);
        mvc.perform(post("/s/" + code)).andExpect(status().isMethodNotAllowed());
    }

    @Test
    public void rejectsATargetOutOfTheAllowedOrigins() throws Exception {
        create("{\"targetUrl\":\"http://evil.com/phishing\",\"ttlSeconds\":3600}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value(13001));
        create("{\"targetUrl\":\"javascript:alert(1)\",\"ttlSeconds\":3600}")
                .andExpect(jsonPath("$.errorCode").value(13001));
    }

    @Test
    public void rejectsAnInvalidValidity() throws Exception {
        create("{\"targetUrl\":\"" + TARGET + "\",\"ttlSeconds\":10}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value(13002));
        create("{\"targetUrl\":\"" + TARGET + "\",\"ttlSeconds\":2592001}")
                .andExpect(jsonPath("$.errorCode").value(13002));
    }

    @Test
    public void rejectsAnInvalidBody() throws Exception {
        create("{\"ttlSeconds\":3600}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value(13000))
                .andExpect(jsonPath("$.message").value(matchesPattern(".*\\[targetUrl\\]")));
        create("{\"targetUrl\":\"" + TARGET + "\"}")
                .andExpect(jsonPath("$.errorCode").value(13000));
        create("{not json")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value(13000));
    }

    @Test
    public void statusCheckWithAllControllersLoaded() throws Exception {
        String basic = "Basic " + Base64.getEncoder().encodeToString(LOGIN.getBytes(StandardCharsets.UTF_8));
        mvc.perform(get(API + "/cinegate-status").header("Authorization", basic))
                .andExpect(status().isOk())
                .andExpect(content().string("alive"));
        mvc.perform(get(API + "/cinegate-status"))
                .andExpect(status().isOk())
                .andExpect(content().string(""));
    }
}
