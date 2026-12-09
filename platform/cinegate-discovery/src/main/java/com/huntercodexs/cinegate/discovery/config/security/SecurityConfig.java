package com.huntercodexs.cinegate.discovery.config.security;

import de.codecentric.boot.admin.server.config.AdminServerProperties;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.security.config.annotation.authentication.builders.AuthenticationManagerBuilder;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.WebSecurityConfigurerAdapter;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.authentication.DelegatingAuthenticationEntryPoint;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.authentication.SavedRequestAwareAuthenticationSuccessHandler;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.www.BasicAuthenticationEntryPoint;
import org.springframework.security.web.util.matcher.AndRequestMatcher;
import org.springframework.security.web.util.matcher.MediaTypeRequestMatcher;
import org.springframework.security.web.util.matcher.NegatedRequestMatcher;
import org.springframework.security.web.util.matcher.RequestHeaderRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.accept.HeaderContentNegotiationStrategy;
import org.springframework.web.filter.ForwardedHeaderFilter;

import javax.servlet.http.HttpSession;
import java.time.Clock;
import java.util.Collections;
import java.util.LinkedHashMap;

/**
 * Security of the discovery (specs 038 and 039).
 * <ul>
 *     <li>Two users (spec 039, R1-R3): the machine user (eureka.security.login, role EUREKA) used by the Eureka clients
 *     and by the Spring Boot Admin reading this instance only reaches /eureka/** and /actuator/**; the human user of
 *     the operator (cinegate.admin.*, role ADMIN, BCrypt hash) reaches everything, including the Admin and the Eureka
 *     dashboard.</li>
 *     <li>HTTP basic for the machines (no session, 401 without the credential).</li>
 *     <li>Form login with a session for the browser (spec 038, as recommended by the Spring Boot Admin): the login page
 *     of the Admin under /admin/login and a logout that really ends the session.</li>
 *     <li>CSRF token for the screens (spec 039, R4), in the XSRF-TOKEN cookie read by the Admin UI; the machine calls
 *     are left out.</li>
 *     <li>Lock after failed logins per user and address (spec 039, R5).</li>
 * </ul>
 */
@Configuration
@EnableConfigurationProperties(AdminSecurityProperties.class)
public class SecurityConfig extends WebSecurityConfigurerAdapter {

    static final String ROLE_ADMIN = "ADMIN";
    static final String ROLE_EUREKA = "EUREKA";

    @Value("${eureka.security.username}")
    String eurekaUsername;

    @Value("${eureka.security.password}")
    String eurekaPassword;

    private final String adminContextPath;
    private final AdminSecurityProperties admin;

    public SecurityConfig(AdminServerProperties adminServer, AdminSecurityProperties admin) {
        this.adminContextPath = adminServer.getContextPath();
        this.admin = admin;
    }

    @Bean
    public LoginAttempts loginAttempts() {
        return new LoginAttempts(admin.getMaxFailedAttempts(), admin.getFailureWindow(), admin.getLockDuration(),
                Clock.systemUTC());
    }

    @Override
    public void configure(AuthenticationManagerBuilder auth) {
        if (admin.getUsername() == null || admin.getUsername().equals(eurekaUsername)) {
            throw new IllegalStateException("cinegate.admin.username must be set and differ from the machine user");
        }
        if (admin.getPasswordHash() == null || !admin.getPasswordHash().startsWith("$2")) {
            throw new IllegalStateException("cinegate.admin.password-hash must be a BCrypt hash");
        }
        InMemoryUserDetailsManager users = new InMemoryUserDetailsManager();
        /*the machine password is sent in clear text by every service in the basic auth (D3): {noop}*/
        users.createUser(User.withUsername(eurekaUsername).password("{noop}" + eurekaPassword).roles(ROLE_EUREKA).build());
        users.createUser(User.withUsername(admin.getUsername()).password("{bcrypt}" + admin.getPasswordHash())
                .roles(ROLE_ADMIN).build());

        LockingAuthenticationProvider provider = new LockingAuthenticationProvider(loginAttempts());
        provider.setUserDetailsService(users);
        provider.setPasswordEncoder(PasswordEncoderFactories.createDelegatingPasswordEncoder());
        auth.authenticationProvider(provider);
    }

    @Override
    protected void configure(HttpSecurity http) throws Exception {
        SavedRequestAwareAuthenticationSuccessHandler savedRequest = new SavedRequestAwareAuthenticationSuccessHandler();
        savedRequest.setTargetUrlParameter("redirectTo");
        savedRequest.setDefaultTargetUrl(adminContextPath + "/");
        /*the login form is for the operator only: another user (the machine user) goes back to the login with error,
        without a session, instead of a 403 page (spec 039)*/
        AuthenticationSuccessHandler successHandler = (request, response, authentication) -> {
            boolean operator = authentication.getAuthorities().stream()
                    .anyMatch(authority -> ("ROLE_" + ROLE_ADMIN).equals(authority.getAuthority()));
            if (operator) {
                savedRequest.onAuthenticationSuccess(request, response, authentication);
                return;
            }
            SecurityContextHolder.clearContext();
            HttpSession session = request.getSession(false);
            if (session != null) {
                session.invalidate();
            }
            response.sendRedirect(request.getContextPath() + adminContextPath + "/login?error");
        };

        http
            /*screens: token in the XSRF-TOKEN cookie (read by the Admin UI, field _csrf in the login and logout forms);
            machine calls (Eureka clients, registration in the Admin, actuator) have no token*/
            .csrf()
            .csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse())
            .ignoringAntMatchers("/eureka/**", adminContextPath + "/instances", "/actuator/**")
            .and()
            .authorizeRequests()
            /*the error page shows the 403 (CSRF, machine user) as it is, instead of asking for a login again*/
            .antMatchers(adminContextPath + "/assets/**", adminContextPath + "/login", "/error").permitAll()
            .antMatchers("/eureka/**", "/actuator/**").hasAnyRole(ROLE_EUREKA, ROLE_ADMIN)
            .anyRequest().hasRole(ROLE_ADMIN)
            .and()
            /*browser (Accept: text/html): redirected to the login page of the Admin*/
            .formLogin()
            .loginPage(adminContextPath + "/login")
            .successHandler(successHandler)
            .and()
            .logout()
            .logoutUrl(adminContextPath + "/logout")
            .logoutSuccessUrl(adminContextPath + "/login?logout")
            .and()
            /*machines: 401 + WWW-Authenticate; XHR of the Admin UI: 401 without the browser dialog*/
            .httpBasic()
            .and()
            .exceptionHandling()
            .authenticationEntryPoint(entryPoint());
    }

    /**
     * Who gets what without a valid credential: the browser page (Accept: text/html, not XHR) goes to the login page;
     * the XHR of the Admin UI gets 401 without WWW-Authenticate (no browser dialog); anything else (Eureka clients,
     * ROUTER, actuator, curl) gets 401 with the basic challenge, as before the spec 038.
     */
    AuthenticationEntryPoint entryPoint() throws Exception {
        RequestMatcher xhr = new RequestHeaderRequestMatcher("X-Requested-With", "XMLHttpRequest");
        MediaTypeRequestMatcher html = new MediaTypeRequestMatcher(new HeaderContentNegotiationStrategy(), MediaType.TEXT_HTML);
        html.setIgnoredMediaTypes(Collections.singleton(MediaType.ALL));

        LinkedHashMap<RequestMatcher, AuthenticationEntryPoint> entryPoints = new LinkedHashMap<>();
        entryPoints.put(xhr, new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED));
        entryPoints.put(new AndRequestMatcher(html, new NegatedRequestMatcher(xhr)),
                new LoginUrlAuthenticationEntryPoint(adminContextPath + "/login"));

        BasicAuthenticationEntryPoint basic = new BasicAuthenticationEntryPoint();
        basic.setRealmName("Realm");
        basic.afterPropertiesSet();

        DelegatingAuthenticationEntryPoint delegating = new DelegatingAuthenticationEntryPoint(entryPoints);
        delegating.setDefaultEntryPoint(basic);
        return delegating;
    }

    /**
     * Through the ROUTER the discovery is reached with the Host of the discovery; the X-Forwarded-* headers of Zuul make
     * the redirects (login page, saved request, logout) point back to the ROUTER instead of jumping to :33000.
     */
    @Bean
    public FilterRegistrationBean<ForwardedHeaderFilter> forwardedHeaderFilter() {
        FilterRegistrationBean<ForwardedHeaderFilter> registration = new FilterRegistrationBean<>(new ForwardedHeaderFilter());
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE);
        return registration;
    }
}
