package com.huntercodexs.cinegate.router.config.filter;

import com.huntercodexs.cinegate.router.config.filter.model.AccessControlRouterEntity;
import com.huntercodexs.cinegate.router.config.filter.repository.AccessControlRouterRepository;
import com.huntercodexs.cinegate.router.config.setup.RouterMessagesSetup;
import com.netflix.zuul.ZuulFilter;
import com.netflix.zuul.context.RequestContext;
import lombok.extern.slf4j.Slf4j;
import net.minidev.json.JSONObject;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.*;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UrlPathHelper;

import javax.servlet.http.HttpServletRequest;
import java.util.Base64;
import java.util.Objects;
import java.util.regex.Pattern;

import static com.huntercodexs.cinegate.router.config.setup.RouterMessagesSetup.*;
import static com.huntercodexs.cinegate.router.config.setup.RouterMessagesSetup.SERVICE_TOKEN_UNKNOWN_ERROR;
import static com.huntercodexs.cinegate.router.config.setup.ServiceStatusMessagesSetup.*;

@Slf4j
@Configuration
public class AccessControlRouterFilter extends ZuulFilter {

    @Value("${authorizator.uri.token}")
    private String uriToken;

    @Value("${authorizator.uri.check-token}")
    private String uriCheckToken;

    @Value("${authorizator.url}")
    private String urlAuthorizator;

    @Value("${eureka.security.login}")
    private String basicAuthRequestCheckServiceStatus;

    /*Base URL of the router itself for the service status check: never derived from the request (Host header),
     *otherwise a client could make the router send the Eureka credential to any host*/
    @Value("${router.status-check.base-url}")
    private String statusCheckBaseUrl;

    /*Spec 039 (R6): networks allowed to reach the Spring Boot Admin through the router (router.admin.allowed-networks)*/
    private AllowedNetworks adminAllowedNetworks;

    @Value("${router.admin.allowed-networks}")
    public void setAdminAllowedNetworks(String adminAllowedNetworks) {
        this.adminAllowedNetworks = AllowedNetworks.parse(adminAllowedNetworks);
    }

    @Autowired
    RestTemplate restTemplate;

    @Autowired
    private AccessControlRouterRepository accessControlRouterRepository;

    private static final String STATUS_SUFFIX = "/cinegate-status";
    /*Partner identity, derived from the Access-Code (never accepted from the client)*/
    static final String PARTNER_HEADER = "X-Partner-Code";
    /*Logged customer (spec 015), derived from the token of a customer Access-Code (never accepted from the client)*/
    static final String CUSTOMER_HEADER = "X-Customer-Id";
    private static final UrlPathHelper URL_PATH_HELPER = new UrlPathHelper();

    /**
     * Decoded path. Returns null when the raw URI carries path parameters, encoded separators or
     * dot-segments: such URIs could bypass the swagger/status shortcuts (e.g. "/x;a=/api-docs") and would
     * also make the service status check call the router recursively, so they are rejected (400).
     */
    static String normalizedPath(HttpServletRequest request) {
        String rawUri = request.getRequestURI();
        if (rawUri == null) {
            return null;
        }
        String lowerRawUri = rawUri.toLowerCase();
        if (rawUri.contains(";") || lowerRawUri.contains("%2f") || lowerRawUri.contains("%3b")
                || lowerRawUri.contains("%2e") || lowerRawUri.contains("%5c") || rawUri.contains("\\")) {
            return null;
        }
        String path = URL_PATH_HELPER.getPathWithinApplication(request);
        if (path.contains("/../") || path.contains("/./") || path.endsWith("/..") || path.endsWith("/.")) {
            return null;
        }
        return path;
    }

    /*Only the springdoc paths of a service: /api-docs/cinegate-<name> and the swagger-ui under the single prefix
    (spec 020: /huntercodexs/api/v1/cinegate/docs/cinegate-<name>/swagger-ui), never a resource path*/
    private static final Pattern DOCUMENTATION_PATH =
            Pattern.compile("^(/api-docs(/.*)?|/huntercodexs/api/v1/cinegate/docs/cinegate-[a-z0-9-]+/swagger-ui(/.*)?)$");

    static boolean isDocumentationPath(String path) {
        return path != null && DOCUMENTATION_PATH.matcher(path).matches();
    }

    /*Spring Boot Admin embedded in the CINEGATE-DISCOVERY (spec 038, zuul.routes.admin): /admin and /admin/... only,
    protected by the login of the discovery (operator user, spec 039), not by Access-Code/token, and only from the
    allowed networks*/
    private static final Pattern ADMIN_PATH = Pattern.compile("^/admin(/.*)?$");

    static boolean isAdminPath(String path) {
        return path != null && ADMIN_PATH.matcher(path).matches();
    }

    /*Public short links of the CINEGATE-SHORTENER (spec 041, zuul.routes.short-links): /s/{code} opened from an e-mail
    by any browser, so no Access-Code, token nor status check; the service answers only GET/HEAD with a 302 to an
    allowed origin (or to the "link expired" screen of the app)*/
    private static final Pattern SHORT_LINK_PATH = Pattern.compile("^/s/.*$");

    static boolean isShortLinkPath(String path) {
        return path != null && SHORT_LINK_PATH.matcher(path).matches();
    }

    @Override
    public String filterType() {
        return "pre";
    }

    @Override
    public int filterOrder() {
        return 1;
    }

    @Override
    public boolean shouldFilter() {
        return true;
    }

    @Override
    public Object run() {

        RequestContext ctx = RequestContext.getCurrentContext();
        String path = normalizedPath(ctx.getRequest());

        /*Path parameters (;), encoded separators or dot-segments: rejected before any other check*/
        if (path == null) {
            return invalidPath(ctx);
        }

        /*The partner identity header is only set by the router*/
        if (ctx.getRequest().getHeader(PARTNER_HEADER) != null) {
            return rejectRequest(ctx, SERVICE_PARTNER_HEADER_ERROR);
        }

        /*The customer identity header is only set by the router*/
        if (ctx.getRequest().getHeader(CUSTOMER_HEADER) != null) {
            return rejectRequest(ctx, SERVICE_CUSTOMER_HEADER_ERROR);
        }

        /*Swagger OpenAPI from services*/
        if (isDocumentationPath(path)) {
            /*forwarding to microservices*/
            ctx.setSendZuulResponse(true);
            return null;
        }

        /*Spring Boot Admin (spec 038): the discovery asks for its own login; only from the allowed networks (spec 039).
        The address is the one of the connection: an X-Forwarded-For sent by the client is not trusted*/
        if (isAdminPath(path)) {
            if (adminAllowedNetworks == null || !adminAllowedNetworks.allows(ctx.getRequest().getRemoteAddr())) {
                log.warn("Admin refused for the address {}", ctx.getRequest().getRemoteAddr());
                return rejectRequest(ctx, SERVICE_ADMIN_NETWORK_ERROR);
            }
            /*forwarding to the discovery*/
            ctx.setSendZuulResponse(true);
            return null;
        }

        /*Short link (spec 041): public, the shortener redirects*/
        if (isShortLinkPath(path)) {
            /*forwarding to the shortener*/
            ctx.setSendZuulResponse(true);
            return null;
        }

        /*Check Service Status*/
        if (path.endsWith(STATUS_SUFFIX)) {
            /*forwarding to microservices*/
            ctx.setSendZuulResponse(true);
            return null;
        }

        int statusService = checkServiceStatus(statusCheckUrl(statusCheckBaseUrl, path));

        if (statusService != SERVICE_STATUS_OK.getCode()) {
            return invalidServiceStatus(ctx, statusService);
        }

        /*Get Token*/
        if (ctx.getRequest().getRequestURI().equals(uriToken)) {
            /*forwarding to microservices*/
            ctx.setSendZuulResponse(true);
            return null;
        }

        /*Access Control*/
        String accessCode = extractAccessCode(ctx.getRequest());
        String token = extractAcessToken(ctx.getRequest());
        String body = "?token="+token;
        AccessControlRouterEntity auth = accessControlRouterRepository.findByAccessCode(accessCode);

        if (auth == null) {
            return invalidAccessCode(ctx, accessCode);
        }

        /*Forward to Microservices after correctly authenticated/authorized*/
        if (!ctx.getRequest().getRequestURI().equals(uriCheckToken)) {

            CheckTokenResult tokenResult = checkToken(token, uriCheckToken, auth.getBasicAuth(), body, accessCode);

            if (!tokenResult.isValid()) {
                return invalidAccessToken(ctx, token, tokenResult.getCode());
            }

            RouterMessagesSetup accessError = accessError(auth, tokenResult, path);
            if (accessError != null) {
                log.warn("Access-Code " + accessCode + " is not allowed on " + path + " (" + accessError.getCode() + ")");
                return rejectRequest(ctx, accessError);
            }

            String partnerCode = partnerCodeFor(auth);
            if (partnerCode != null) {
                ctx.addZuulRequestHeader(PARTNER_HEADER, partnerCode);
            }

            String customerId = customerIdFor(auth, tokenResult);
            if (customerId != null) {
                ctx.addZuulRequestHeader(CUSTOMER_HEADER, customerId);
            }

            /*forwarding to microservices*/
            ctx.setSendZuulResponse(true);
            return null;
        }

        /*Check Token*/
        /*forwarding to microservices*/
        ctx.setSendZuulResponse(true);
        return null;

    }

    /*Status check URL: configured router base URL + the normalized path (the request URL carries the Host header)*/
    static String statusCheckUrl(String baseUrl, String path) {
        String base = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        return base + path;
    }

    /**
     * Rules applied after a valid token, in order. Returns null when the request may be forwarded.
     * <ol>
     *     <li>The token belongs to the client of the Access-Code, and customer tokens only to customer
     *     Access-Codes (50014): a customer app token never gains operator, partner or internal powers.</li>
     *     <li>Route rules (50011, 50009).</li>
     *     <li>Customer Access-Codes: without a logged customer only the anonymous routes are reachable (50013).</li>
     * </ol>
     */
    static RouterMessagesSetup accessError(AccessControlRouterEntity auth, CheckTokenResult token, String path) {
        String clientId = auth.clientId();
        if (clientId == null || !clientId.equals(token.getClientId())
                || (token.isCustomerToken() && !auth.isCustomerAccess())) {
            return SERVICE_TOKEN_CLIENT_MISMATCH_ERROR;
        }
        RouterMessagesSetup routeError = routeError(auth, path);
        if (routeError != null) {
            return routeError;
        }
        if (auth.isCustomerAccess() && token.customerId() == null && !auth.allowsAnonymousPath(path)) {
            return SERVICE_CUSTOMER_LOGIN_REQUIRED_ERROR;
        }
        return null;
    }

    /*X-Customer-Id forwarded to the service: only customer Access-Codes with a logged customer*/
    static String customerIdFor(AccessControlRouterEntity auth, CheckTokenResult token) {
        if (!auth.isCustomerAccess() || auth.isInternalAccess()) {
            return null;
        }
        return token.customerId();
    }

    /**
     * Route rules of an authenticated Access-Code: internal routes only for internal Access-Codes (50011), then
     * the allowed route prefixes (50009, e.g. a partner only reaches CINEGATE-PARTNER-INTEGRATION).
     * Returns null when the route is allowed.
     */
    static RouterMessagesSetup routeError(AccessControlRouterEntity auth, String path) {
        if (AccessControlRouterEntity.isInternalPath(path) && !auth.isInternalAccess()) {
            return SERVICE_INTERNAL_ROUTE_ERROR;
        }
        if (!auth.allowsPath(path)) {
            return SERVICE_ROUTE_FORBIDDEN_ERROR;
        }
        return null;
    }

    /*X-Partner-Code forwarded to the service; internal Access-Codes never act as a partner*/
    static String partnerCodeFor(AccessControlRouterEntity auth) {
        if (auth.isInternalAccess() || auth.getPartnerCode() == null || auth.getPartnerCode().trim().isEmpty()) {
            return null;
        }
        return auth.getPartnerCode().trim();
    }

    protected JSONObject setErrorResponse(int code, String msg) {
        JSONObject response = new JSONObject();
        response.appendField("code", code);
        response.appendField("message", msg);
        return response;
    }

    protected HttpHeaders httpRequestHeaders(String auth, String accessCode) {
        HttpHeaders httpHeaders = new HttpHeaders();
        httpHeaders.setContentType(MediaType.APPLICATION_JSON);
        if (auth != null) {
            httpHeaders.set("Authorization", "Basic " + auth.replaceFirst("Basic ", ""));
        }
        if (accessCode != null) {
            httpHeaders.set("Access-Code", accessCode);
        }
        return httpHeaders;
    }

    protected String extractAccessCode(HttpServletRequest request) {
        String accessCode = request.getHeader("Access-Code");
        return accessCode == null ? null : accessCode.replaceAll(" ", "");
    }

    protected String extractAcessToken(HttpServletRequest request) {
        String authorization = request.getHeader("Authorization");
        return authorization == null ? null : authorization.replaceFirst("Bearer", "").replaceAll(" ", "");
    }

    public CheckTokenResult checkToken(String token, String uriCheckToken, String auth, String body, String accessCode) {
        HttpEntity<String> httpEntity = new HttpEntity<>(body, httpRequestHeaders(auth, accessCode));
        try {
            ResponseEntity<JSONObject> result = restTemplate.postForEntity(
                    urlAuthorizator + uriCheckToken + "?token={token}", httpEntity, JSONObject.class, token);
            if (result.getBody() != null) {
                return CheckTokenResult.valid(result.getBody());
            }
            log.error(SERVICE_TOKEN_ACCESS_TOKEN_ERROR.getMessage());
            return CheckTokenResult.error(SERVICE_TOKEN_ACCESS_TOKEN_ERROR.getCode());
        } catch (HttpStatusCodeException he) {
            log.error("EXCEPTION[CHECK-TOKEN]: " + he.getStatusCode().value());
            switch (he.getStatusCode().value()) {
                case 400: return CheckTokenResult.error(SERVICE_TOKEN_ACCESS_TOKEN_ERROR.getCode());
                case 404: return CheckTokenResult.error(SERVICE_TOKEN_NOT_FOUND_ERROR.getCode());
                case 500: return CheckTokenResult.error(SERVICE_TOKEN_INTERNAL_ERROR.getCode());
                case 502: return CheckTokenResult.error(SERVICE_TOKEN_BAD_GATEWAY_ERROR.getCode());
                default: return CheckTokenResult.error(SERVICE_TOKEN_UNKNOWN_ERROR.getCode());
            }
        } catch (RuntimeException re) {
            log.error("EXCEPTION[CHECK-TOKEN]: " + re.getMessage());
            return CheckTokenResult.error(SERVICE_TOKEN_UNKNOWN_ERROR.getCode());
        }
    }

    public int checkServiceStatus(String url) {
        String basicAuthRequest = new String(Base64.getEncoder().encode(basicAuthRequestCheckServiceStatus.getBytes()));
        HttpEntity<String> httpEntity = new HttpEntity<>(null, httpRequestHeaders(basicAuthRequest, null));
        try {
            ResponseEntity<String> result = restTemplate.exchange(url + STATUS_SUFFIX, HttpMethod.GET, httpEntity, String.class);
            if (Objects.equals(result.getBody(), "alive")) {
                return SERVICE_STATUS_OK.getCode();
            }
            log.error(SERVICE_STATUS_BASIC_AUTH_ERROR.getMessage());
            return SERVICE_STATUS_BASIC_AUTH_ERROR.getCode();
        } catch (HttpStatusCodeException he) {
            log.error("EXCEPTION[CHECK-STATUS]: " + he.getStatusCode().value());
            switch (he.getStatusCode().value()) {
                case 400: return SERVICE_STATUS_BAD_REQUEST_ERROR.getCode();
                case 404: return SERVICE_STATUS_NOT_FOUND_ERROR.getCode();
                case 500: return SERVICE_STATUS_INTERNAL_ERROR.getCode();
                case 502: return SERVICE_STATUS_BAD_GATEWAY_ERROR.getCode();
                default: return SERVICE_STATUS_UNKNOWN_ERROR.getCode();
            }
        } catch (RuntimeException re) {
            log.error("EXCEPTION[CHECK-STATUS]: " + re.getMessage());
            return SERVICE_STATUS_UNKNOWN_ERROR.getCode();
        }
    }

    public Object invalidServiceStatus(RequestContext ctx, int statusService) {

        JSONObject response = setErrorResponse(
                SERVICE_STATUS_UNKNOWN_ERROR.getCode(),
                SERVICE_STATUS_UNKNOWN_ERROR.getMessage());
        HttpStatus status = SERVICE_STATUS_UNKNOWN_ERROR.getHttpStatus();

        switch (statusService) {
            case 50001:
                response = setErrorResponse(
                        SERVICE_STATUS_BASIC_AUTH_ERROR.getCode(),
                        SERVICE_STATUS_BASIC_AUTH_ERROR.getMessage());
                status = SERVICE_STATUS_BASIC_AUTH_ERROR.getHttpStatus();
                break;
            case 50002:
                response = setErrorResponse(
                        SERVICE_STATUS_BAD_REQUEST_ERROR.getCode(),
                        SERVICE_STATUS_BAD_REQUEST_ERROR.getMessage());
                status = SERVICE_STATUS_BAD_REQUEST_ERROR.getHttpStatus();
                break;
            case 50003:
                response = setErrorResponse(
                        SERVICE_STATUS_NOT_FOUND_ERROR.getCode(),
                        SERVICE_STATUS_NOT_FOUND_ERROR.getMessage());
                status = SERVICE_STATUS_NOT_FOUND_ERROR.getHttpStatus();
                break;
            case 50004:
                response = setErrorResponse(
                        SERVICE_STATUS_INTERNAL_ERROR.getCode(),
                        SERVICE_STATUS_INTERNAL_ERROR.getMessage());
                status = SERVICE_STATUS_INTERNAL_ERROR.getHttpStatus();
                break;
            case 50005:
                response = setErrorResponse(
                        SERVICE_STATUS_BAD_GATEWAY_ERROR.getCode(),
                        SERVICE_STATUS_BAD_GATEWAY_ERROR.getMessage());
                status = SERVICE_STATUS_BAD_GATEWAY_ERROR.getHttpStatus();
                break;
            case 50006:
                response = setErrorResponse(
                        SERVICE_STATUS_UNKNOWN_ERROR.getCode(),
                        SERVICE_STATUS_UNKNOWN_ERROR.getMessage());
                status = SERVICE_STATUS_UNKNOWN_ERROR.getHttpStatus();
                break;

        }

        /*not forwarding to microservices*/
        ctx.setSendZuulResponse(false);
        ctx.setResponseStatusCode(status.value());
        ctx.setResponseBody(response.toJSONString());
        ctx.getResponse().setContentType("application/json");

        return ctx;
    }

    public Object invalidPath(RequestContext ctx) {
        JSONObject response = setErrorResponse(
                SERVICE_INVALID_PATH_ERROR.getCode(),
                SERVICE_INVALID_PATH_ERROR.getMessage());

        /*not forwarding to the microservices*/
        ctx.setSendZuulResponse(false);
        ctx.setResponseStatusCode(SERVICE_INVALID_PATH_ERROR.getHttpStatus().value());
        ctx.setResponseBody(response.toJSONString());
        ctx.getResponse().setContentType("application/json");

        return ctx;
    }

    public Object rejectRequest(RequestContext ctx, RouterMessagesSetup error) {
        JSONObject response = setErrorResponse(error.getCode(), error.getMessage());

        /*not forwarding to the microservices*/
        ctx.setSendZuulResponse(false);
        ctx.setResponseStatusCode(error.getHttpStatus().value());
        ctx.setResponseBody(response.toJSONString());
        ctx.getResponse().setContentType("application/json");

        return ctx;
    }

    public Object invalidAccessCode(RequestContext ctx, String accessCode) {
        JSONObject response = setErrorResponse(
                SERVICE_TOKEN_ACCESS_CODE_ERROR.getCode(),
                SERVICE_TOKEN_ACCESS_CODE_ERROR.getMessage() + " " + accessCode);

        /*not forwarding to the microservices*/
        ctx.setSendZuulResponse(false);
        ctx.setResponseStatusCode(HttpStatus.UNAUTHORIZED.value());
        ctx.setResponseBody(response.toJSONString());
        ctx.getResponse().setContentType("application/json");

        return ctx;
    }

    public Object invalidAccessToken(RequestContext ctx, String token, int validToken) {

        JSONObject response = setErrorResponse(
                SERVICE_TOKEN_UNKNOWN_ERROR.getCode(),
                SERVICE_TOKEN_UNKNOWN_ERROR.getMessage());
        HttpStatus status = SERVICE_TOKEN_UNKNOWN_ERROR.getHttpStatus();

        switch (validToken) {
            case 50002:
                response = setErrorResponse(
                        SERVICE_TOKEN_ACCESS_TOKEN_ERROR.getCode(),
                        SERVICE_TOKEN_ACCESS_TOKEN_ERROR.getMessage() + " " + token);
                status = SERVICE_TOKEN_ACCESS_TOKEN_ERROR.getHttpStatus();
                break;
            case 50003:
                response = setErrorResponse(
                        SERVICE_TOKEN_BAD_REQUEST_ERROR.getCode(),
                        SERVICE_TOKEN_BAD_REQUEST_ERROR.getMessage());
                status = SERVICE_TOKEN_BAD_REQUEST_ERROR.getHttpStatus();
                break;
            case 50004:
                response = setErrorResponse(
                        SERVICE_TOKEN_NOT_FOUND_ERROR.getCode(),
                        SERVICE_TOKEN_NOT_FOUND_ERROR.getMessage());
                status = SERVICE_TOKEN_NOT_FOUND_ERROR.getHttpStatus();
                break;
            case 50005:
                response = setErrorResponse(
                        SERVICE_TOKEN_INTERNAL_ERROR.getCode(),
                        SERVICE_TOKEN_INTERNAL_ERROR.getMessage());
                status = SERVICE_TOKEN_INTERNAL_ERROR.getHttpStatus();
                break;
            case 50006:
                response = setErrorResponse(
                        SERVICE_TOKEN_BAD_GATEWAY_ERROR.getCode(),
                        SERVICE_TOKEN_BAD_GATEWAY_ERROR.getMessage());
                status = SERVICE_TOKEN_BAD_GATEWAY_ERROR.getHttpStatus();
                break;
            case 50007:
                response = setErrorResponse(
                        SERVICE_TOKEN_UNKNOWN_ERROR.getCode(),
                        SERVICE_TOKEN_UNKNOWN_ERROR.getMessage());
                status = SERVICE_TOKEN_UNKNOWN_ERROR.getHttpStatus();
                break;

        }

        /*not forwarding to the microservices*/
        ctx.setSendZuulResponse(false);
        ctx.setResponseStatusCode(status.value());
        ctx.setResponseBody(response.toJSONString());
        ctx.getResponse().setContentType("application/json");

        return ctx;
    }

}
