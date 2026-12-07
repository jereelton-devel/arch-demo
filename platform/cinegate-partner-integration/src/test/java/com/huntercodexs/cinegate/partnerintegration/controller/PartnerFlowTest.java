package com.huntercodexs.cinegate.partnerintegration.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.huntercodexs.cinegate.partnerintegration.config.error.ApiExceptionHandler;
import com.huntercodexs.cinegate.partnerintegration.connector.PartnerConnector;
import com.huntercodexs.cinegate.partnerintegration.connector.PartnerConnectors;
import com.huntercodexs.cinegate.partnerintegration.database.model.PartnerEntity;
import com.huntercodexs.cinegate.partnerintegration.database.repository.PartnerRepository;
import com.huntercodexs.cinegate.partnerintegration.domain.BaseUrl;
import com.huntercodexs.cinegate.partnerintegration.domain.CinemaAddress;
import com.huntercodexs.cinegate.partnerintegration.domain.ConnectorType;
import com.huntercodexs.cinegate.partnerintegration.domain.Money;
import com.huntercodexs.cinegate.partnerintegration.domain.MovieDetails;
import com.huntercodexs.cinegate.partnerintegration.domain.Showtime;
import com.huntercodexs.cinegate.partnerintegration.domain.ShowtimeId;
import com.huntercodexs.cinegate.partnerintegration.service.PartnerService;
import org.junit.Before;
import org.junit.Test;
import org.springframework.http.converter.StringHttpMessageConverter;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.Optional;

import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Spec 036: cinemas with their address (filter by city/state) and the media of the showtimes. */
public class PartnerFlowTest {

    private static final String API = "/huntercodexs/api/v1/cinegate";

    private final PartnerEntity demo = PartnerEntity.register("CINE-DEMO", "Cine Demo",
            BaseUrl.of("http://localhost:33010"), ConnectorType.SIMULATOR)
            .locatedAt(new CinemaAddress("01310-100", "Avenida Paulista", "1000", "Bela Vista", "São Paulo", "SP"));
    private final PartnerEntity centro = PartnerEntity.register("CINE-CENTRO", "Cine Demo Centro",
            BaseUrl.of("http://localhost:33010"), ConnectorType.SIMULATOR)
            .locatedAt(new CinemaAddress("20050-008", "Rua da Carioca", "50", "Centro", "Rio de Janeiro", "RJ"));
    private final PartnerEntity old = PartnerEntity.register("OLD", "Sem endereco",
            BaseUrl.of("http://localhost:33010"), ConnectorType.SIMULATOR);

    private PartnerConnector connector;
    private MockMvc mvc;

    @Before
    public void setUp() {
        PartnerRepository repository = mock(PartnerRepository.class);
        when(repository.findAllByOrderByIdAsc()).thenReturn(Arrays.asList(demo, centro, old));
        when(repository.findByPublicId(demo.getPublicId())).thenReturn(Optional.of(demo));
        connector = mock(PartnerConnector.class);
        when(connector.type()).thenReturn(ConnectorType.SIMULATOR);

        PartnerService service = new PartnerService();
        ReflectionTestUtils.setField(service, "repository", repository);
        ReflectionTestUtils.setField(service, "connectors", new PartnerConnectors(Collections.singletonList(connector)));
        PartnerController controller = new PartnerController();
        ReflectionTestUtils.setField(controller, "service", service);

        ObjectMapper mapper = new ObjectMapper().findAndRegisterModules()
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        mvc = MockMvcBuilders.standaloneSetup(controller)
                .addPlaceholderValue("api.prefix", API)
                .setControllerAdvice(new ApiExceptionHandler())
                .setMessageConverters(new StringHttpMessageConverter(), new MappingJackson2HttpMessageConverter(mapper))
                .build();
    }

    @Test
    public void listsTheCinemasWithTheirAddress() throws Exception {
        mvc.perform(get(API + "/partners"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].code").value("CINE-DEMO"))
                .andExpect(jsonPath("$[0].address.postalCode").value("01310-100"))
                .andExpect(jsonPath("$[0].address.city").value("São Paulo"))
                .andExpect(jsonPath("$[0].address.state").value("SP"))
                .andExpect(jsonPath("$[1].address.district").value("Centro"))
                .andExpect(jsonPath("$[2].address").value(nullValue()))
                .andExpect(jsonPath("$[0].baseUrl").doesNotExist());
    }

    @Test
    public void filtersByCityAndState() throws Exception {
        mvc.perform(get(API + "/partners").param("city", "sao paulo"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].code").value("CINE-DEMO"));
        mvc.perform(get(API + "/partners").param("state", "rj"))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].code").value("CINE-CENTRO"));
        mvc.perform(get(API + "/partners").param("city", "Campinas").param("state", "SP"))
                .andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get(API + "/partners").param("state", "SAO"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value(8000));
    }

    @Test
    public void showtimesCarryTheMediaOfThePartnerAndDropInvalidAddresses() throws Exception {
        when(connector.showtimes(any())).thenReturn(Arrays.asList(
                new Showtime(ShowtimeId.of("1"), "Filme", "Sala 1", LocalDateTime.of(2026, 12, 8, 20, 0),
                        LocalDateTime.of(2026, 12, 8, 22, 0), Money.of("30"), null, null,
                        "http://localhost:4300/media/posters/filme.png", "javascript:alert(1)"),
                new Showtime(ShowtimeId.of("2"), "Outro", "Sala 2", LocalDateTime.of(2026, 12, 8, 21, 0),
                        Money.of("25"), null, null)));

        mvc.perform(get(API + "/partners/" + demo.getPublicId() + "/showtimes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].posterUrl").value("http://localhost:4300/media/posters/filme.png"))
                .andExpect(jsonPath("$[0].bannerUrl").value(nullValue()))
                .andExpect(jsonPath("$[1].posterUrl").value(nullValue()));
    }

    @Test
    public void showtimesCarryTheMovieSheetOfThePartnerBySpec036() throws Exception {
        MovieDetails sheet = MovieDetails.sanitized()
                .originalTitle("The Last Algorithm")
                .synopsis("Uma IA encontra a última linha.")
                .ageRating("12")
                .contentDescriptors(Arrays.asList("Violência"))
                .genres(Arrays.asList("Ficção científica", "Drama"))
                .director("Helena Vasconcelos")
                .cast(Arrays.asList("Rafael Monteiro", "Lúcia Andrade"))
                .country("Brasil")
                .releaseYear(2026)
                .distributor("Distribuidora Demo")
                .trailerUrl("http://localhost:4300/media/banners/x.webm")
                .build();
        when(connector.showtimes(any())).thenReturn(Arrays.asList(
                new Showtime(ShowtimeId.of("1"), "Filme", "Sala 1", LocalDateTime.of(2026, 12, 8, 20, 0),
                        LocalDateTime.of(2026, 12, 8, 22, 0), Money.of("30"), null, null, null, null, sheet),
                new Showtime(ShowtimeId.of("2"), "Outro", "Sala 2", LocalDateTime.of(2026, 12, 8, 21, 0),
                        Money.of("25"), null, null)));

        mvc.perform(get(API + "/partners/" + demo.getPublicId() + "/showtimes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].movie.originalTitle").value("The Last Algorithm"))
                .andExpect(jsonPath("$[0].movie.synopsis").value("Uma IA encontra a última linha."))
                .andExpect(jsonPath("$[0].movie.ageRating").value("12"))
                .andExpect(jsonPath("$[0].movie.contentDescriptors[0]").value("Violência"))
                .andExpect(jsonPath("$[0].movie.genres.length()").value(2))
                .andExpect(jsonPath("$[0].movie.director").value("Helena Vasconcelos"))
                .andExpect(jsonPath("$[0].movie.cast[1]").value("Lúcia Andrade"))
                .andExpect(jsonPath("$[0].movie.country").value("Brasil"))
                .andExpect(jsonPath("$[0].movie.releaseYear").value(2026))
                .andExpect(jsonPath("$[0].movie.distributor").value("Distribuidora Demo"))
                .andExpect(jsonPath("$[0].movie.trailerUrl").value("http://localhost:4300/media/banners/x.webm"))
                .andExpect(jsonPath("$[1].movie").value(nullValue()));
    }
}
