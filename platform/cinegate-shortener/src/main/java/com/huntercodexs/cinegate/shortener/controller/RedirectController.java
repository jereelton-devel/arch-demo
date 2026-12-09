package com.huntercodexs.cinegate.shortener.controller;

import com.huntercodexs.cinegate.shortener.service.ShortLinkService;
import io.swagger.v3.oas.annotations.Hidden;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpServletRequest;

/**
 * Public short link (spec 041, R5): {@code GET /s/{code}} through the ROUTER (no Access-Code, token nor status check)
 * answers 302 to the target. An expired, unknown or malformed code goes to the "link expired" screen of the app,
 * without telling which case it was. The target may carry a token: no caching and no referrer.
 */
@RestController
@Tag(name = "Short link", description = "Public redirect of a short link (GET /s/{code} on the ROUTER)")
public class RedirectController {

    static final String REFERRER_POLICY = "Referrer-Policy";

    private final ShortLinkService service;
    private final String expiredRedirect;

    public RedirectController(ShortLinkService service,
                              @Value("${shortener.expired-redirect}") String expiredRedirect) {
        this.service = service;
        this.expiredRedirect = expiredRedirect;
    }

    @Operation(summary = "Open a short link",
            description = "302 to the target; expired, unknown or malformed code: 302 to the \"link expired\" screen "
                    + "of the app. HEAD answers the same without counting the click")
    @ApiResponse(responseCode = "302", description = "Redirect (Location)")
    @RequestMapping(path = "/s/{code}", method = {RequestMethod.GET, RequestMethod.HEAD})
    public ResponseEntity<Void> open(@Parameter(description = "12 base62 characters") @PathVariable String code,
                                     HttpServletRequest request) {
        boolean countClick = RequestMethod.GET.name().equals(request.getMethod());
        return redirect(service.resolve(code, countClick).orElse(expiredRedirect));
    }

    /*anything else under /s/ (no code, extra segments) is not a link either*/
    @Hidden
    @RequestMapping(path = {"/s", "/s/", "/s/**"}, method = {RequestMethod.GET, RequestMethod.HEAD})
    public ResponseEntity<Void> notALink() {
        return redirect(expiredRedirect);
    }

    private static ResponseEntity<Void> redirect(String location) {
        return ResponseEntity.status(HttpStatus.FOUND)
                .header(HttpHeaders.LOCATION, location)
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .header(REFERRER_POLICY, "no-referrer")
                .build();
    }
}
