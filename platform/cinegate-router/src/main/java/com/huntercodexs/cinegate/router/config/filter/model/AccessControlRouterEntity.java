package com.huntercodexs.cinegate.router.config.filter.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import javax.persistence.*;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Base64;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Entity(name = "access_control_router")
public class AccessControlRouterEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    private Long id;

    @Column
    private String accessCode;

    @Column
    private String basicAuth;

    @Column
    private String grantType;

    @Column
    private String urlCheckToken;

    @Column
    private int status;

    @Column
    private String createdAt;

    @Column
    private String updatedAt;

    @Column
    private String deletedAt;

    /**
     * Comma-separated route patterns this Access-Code may reach. Empty = every route (platform Access-Codes).
     * See {@link #matchesAny(String, String)} for the pattern syntax.
     */
    @Column(length = 1000)
    private String allowedRoutes;

    /*Partner (CINEGATE-PARTNER-INTEGRATION code) identified by this Access-Code; forwarded as X-Partner-Code*/
    @Column(length = 40)
    private String partnerCode;

    /*Internal service account (spec 003): the only kind of Access-Code allowed on /internal/ routes*/
    @Column(nullable = false, columnDefinition = "tinyint(1) not null default 0")
    private boolean internalAccess;

    /*Customer app (spec 015): the router forwards the logged customer as X-Customer-Id*/
    @Column(nullable = false, columnDefinition = "tinyint(1) not null default 0")
    private boolean customerAccess;

    /*Customer app (spec 015): the only routes reachable without a logged customer. Empty = none*/
    @Column(length = 1000)
    private String anonymousRoutes;

    /**
     * Internal routes (callbacks between services, e.g. ".../api/internal/orders/1/payment-events") have a path
     * segment "internal" and are reserved to internal Access-Codes.
     */
    public static boolean isInternalPath(String path) {
        return path != null && (path.contains("/internal/") || path.endsWith("/internal"));
    }

    public boolean allowsPath(String path) {
        if (allowedRoutes == null || allowedRoutes.trim().isEmpty()) {
            return true;
        }
        return matchesAny(allowedRoutes, path);
    }

    /*Routes a customer Access-Code accepts with an anonymous token (no logged customer)*/
    public boolean allowsAnonymousPath(String path) {
        return anonymousRoutes != null && matchesAny(anonymousRoutes, path);
    }

    /**
     * OAuth2 client of this Access-Code, taken from the basic credential ("client:secret" in base64). The token
     * used with the Access-Code must belong to this client (spec 015). Null when the credential is unreadable.
     */
    public String clientId() {
        if (basicAuth == null || basicAuth.trim().isEmpty()) {
            return null;
        }
        try {
            String decoded = new String(Base64.getDecoder().decode(basicAuth.replaceFirst("Basic ", "").trim()),
                    StandardCharsets.UTF_8);
            int separator = decoded.indexOf(':');
            return separator > 0 ? decoded.substring(0, separator) : null;
        } catch (IllegalArgumentException invalidBase64) {
            return null;
        }
    }

    /**
     * Comma-separated route patterns, matched by whole path segments:
     * <ul>
     *     <li>a pattern is a prefix: "/a/b" matches "/a/b" and "/a/b/c", never "/a/bc";</li>
     *     <li>a segment "*" matches any single segment: "/partners/*&#47;showtimes" matches "/partners/1/showtimes/x";</li>
     *     <li>a trailing "$" requires the exact path: "/partners$" matches "/partners" only.</li>
     * </ul>
     */
    public static boolean matchesAny(String patterns, String path) {
        if (patterns == null || path == null) {
            return false;
        }
        return Arrays.stream(patterns.split(","))
                .map(String::trim)
                .filter(pattern -> !pattern.isEmpty())
                .anyMatch(pattern -> matches(pattern, path));
    }

    static boolean matches(String pattern, String path) {
        boolean exact = pattern.endsWith("$");
        String[] expected = segments(exact ? pattern.substring(0, pattern.length() - 1) : pattern);
        String[] actual = segments(path);
        if (exact ? actual.length != expected.length : actual.length < expected.length) {
            return false;
        }
        for (int i = 0; i < expected.length; i++) {
            if (!expected[i].equals("*") && !expected[i].equals(actual[i])) {
                return false;
            }
        }
        return true;
    }

    private static String[] segments(String path) {
        return Arrays.stream(path.split("/")).filter(segment -> !segment.isEmpty()).toArray(String[]::new);
    }

}
