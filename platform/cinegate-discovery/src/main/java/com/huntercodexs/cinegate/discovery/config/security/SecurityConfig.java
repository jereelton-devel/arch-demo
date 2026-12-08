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
import org.springframework.security.crypto.password.NoOpPasswordEncoder;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.authentication.DelegatingAuthenticationEntryPoint;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;
import org.springframework.security.web.authentication.SavedRequestAwareAuthenticationSuccessHandler;
import org.springframework.security.web.authentication.www.BasicAuthenticationEntryPoint;
import org.springframework.security.web.util.matcher.AndRequestMatcher;
import org.springframework.security.web.util.matcher.MediaTypeRequestMatcher;
import org.springframework.security.web.util.matcher.NegatedRequestMatcher;
import org.springframework.security.web.util.matcher.RequestHeaderRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.accept.HeaderContentNegotiationStrategy;
import org.springframework.web.filter.ForwardedHeaderFilter;

import java.util.Collections;
import java.util.LinkedHashMap;

/**
 * One credential (eureka.security.login) for everything in the discovery.
 * <ul>
 *     <li>HTTP basic for the machines: Eureka clients, the status check of the ROUTER and the Spring Boot Admin reading
 *     this instance (no session, 401 without the credential).</li>
 *     <li>Form login with a session for the browser (spec 038, as recommended by the Spring Boot Admin): the login page
 *     of the Admin under /admin/login and a logout that really ends the session. With basic only, the browser keeps
 *     resending the credential and the logout of the Admin (POST /admin/logout) had nowhere to go (404).</li>
 * </ul>
 */
@Configuration
public class SecurityConfig extends WebSecurityConfigurerAdapter {

    @Value("${eureka.security.username}")
    String eurekaUsername;

    @Value("${eureka.security.password}")
    String eurekaPassword;

    private final String adminContextPath;

    public SecurityConfig(AdminServerProperties adminServer) {
        this.adminContextPath = adminServer.getContextPath();
    }

    @Override
    public void configure(AuthenticationManagerBuilder auth) throws Exception {
        auth.inMemoryAuthentication()
            .passwordEncoder(NoOpPasswordEncoder.getInstance())
            .withUser(eurekaUsername)
            .password(eurekaPassword)
            .authorities("ADMIN");
    }

    @Override
    protected void configure(HttpSecurity http) throws Exception {
        SavedRequestAwareAuthenticationSuccessHandler successHandler = new SavedRequestAwareAuthenticationSuccessHandler();
        successHandler.setTargetUrlParameter("redirectTo");
        successHandler.setDefaultTargetUrl(adminContextPath + "/");

        http
            .csrf()
            .disable()
            .authorizeRequests()
            .antMatchers(adminContextPath + "/assets/**", adminContextPath + "/login").permitAll()
            .anyRequest().authenticated()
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
