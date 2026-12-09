package com.huntercodexs.cinegate.users.account;

import com.huntercodexs.cinegate.users.account.client.AddressClient;
import com.huntercodexs.cinegate.users.account.client.CredentialClient;
import com.huntercodexs.cinegate.users.account.client.MailerClient;
import com.huntercodexs.cinegate.users.account.client.ShortLinkClient;
import com.huntercodexs.cinegate.users.account.dto.SignUpRequestDto;
import com.huntercodexs.cinegate.users.account.service.AccountService;
import com.huntercodexs.cinegate.users.account.service.TermsService;
import com.huntercodexs.cinegate.users.database.model.EmailVerificationEntity;
import com.huntercodexs.cinegate.users.database.model.UserEntity;
import com.huntercodexs.cinegate.users.database.repository.EmailVerificationRepository;
import com.huntercodexs.cinegate.users.database.repository.UserRepository;
import com.huntercodexs.cinegate.users.domain.Cpf;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/**
 * In-memory users and verifications behind mocked repositories, mocked clients and a fixed clock
 * (2026-12-03T10:00Z), shared by the account tests.
 */
public class AccountFixtures {

    public static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 3, 10, 0, 0);
    public static final String CPF = "529.982.247-25";

    /*public id returned by the mocked CINEGATE-USER-ADDRESSES*/
    public static final String ADDRESS_ID = "5a5a5a5a-0000-4000-8000-000000000500";

    public final Map<Long, UserEntity> userTable = new HashMap<>();
    public final List<EmailVerificationEntity> verificationTable = new ArrayList<>();
    public final UserRepository users = mock(UserRepository.class);
    public final EmailVerificationRepository verifications = mock(EmailVerificationRepository.class);
    public final AddressClient addresses = mock(AddressClient.class);
    public final CredentialClient credentials = mock(CredentialClient.class);
    public final MailerClient mailer = mock(MailerClient.class);
    /*spec 041: by default the shortener is not available (long link); tests stub it to get a short link*/
    public final ShortLinkClient shortLinks = mock(ShortLinkClient.class);
    public final MutableClock clock = new MutableClock(NOW.toInstant(ZoneOffset.UTC));
    public final AccountService service;
    private final AtomicLong ids = new AtomicLong(100);

    public final TermsService terms;

    public AccountFixtures() {
        this("1.0");
    }

    /*termsVersion: version in force (spec 016: "1.1" with accounts of "1.0")*/
    public AccountFixtures(String termsVersion) {
        terms = new TermsService(termsVersion);
        when(users.saveAndFlush(any(UserEntity.class))).thenAnswer(i -> store(i.getArgument(0)));
        when(users.save(any(UserEntity.class))).thenAnswer(i -> store(i.getArgument(0)));
        when(users.findById(anyLong())).thenAnswer(i -> Optional.ofNullable(userTable.get(i.<Long>getArgument(0))));
        when(users.findByPublicId(anyString())).thenAnswer(i -> userTable.values().stream()
                .filter(u -> u.getPublicId().equals(i.getArgument(0))).findFirst());
        when(users.findByEmail(any())).thenAnswer(i -> userTable.values().stream()
                .filter(u -> u.getEmail().equals(i.getArgument(0))).findFirst());
        when(users.existsByDocument(any())).thenAnswer(i -> userTable.values().stream()
                .anyMatch(u -> i.getArgument(0).equals(u.getDocument())));
        doAnswer(i -> userTable.remove(i.<Long>getArgument(0))).when(users).deleteById(anyLong());

        when(verifications.save(any(EmailVerificationEntity.class))).thenAnswer(i -> {
            EmailVerificationEntity entity = i.getArgument(0);
            if (!verificationTable.contains(entity)) {
                verificationTable.add(entity);
            }
            return entity;
        });
        when(verifications.findByTokenHash(any())).thenAnswer(i -> verificationTable.stream()
                .filter(v -> v.getTokenHash().equals(i.getArgument(0))).findFirst());
        when(verifications.findByUserIdAndUsedAtIsNull(anyLong())).thenAnswer(i -> {
            List<EmailVerificationEntity> open = new ArrayList<>();
            verificationTable.stream().filter(v -> v.getUserId().equals(i.getArgument(0)) && v.getUsedAt() == null)
                    .forEach(open::add);
            return open;
        });
        when(verifications.findFirstByUserIdOrderByCreatedAtDesc(anyLong())).thenAnswer(i -> verificationTable.stream()
                .filter(v -> v.getUserId().equals(i.getArgument(0)))
                .reduce((first, second) -> second));

        when(addresses.create(anyString(), any(), any(), any())).thenReturn(ADDRESS_ID);
        when(mailer.send(anyString(), any(), any())).thenReturn(true);
        when(shortLinks.shorten(anyString(), any())).thenReturn(Optional.empty());

        service = new AccountService(users, verifications, terms, addresses, credentials, mailer, shortLinks,
                clock, 24, 60, "http://app/verify?token=");
    }

    /*User by its public id (spec 025)*/
    public UserEntity user(String publicId) {
        return userTable.values().stream().filter(u -> u.getPublicId().equals(publicId)).findFirst().orElse(null);
    }

    private UserEntity store(UserEntity user) {
        if (user.getId() == null) {
            user.setId(ids.incrementAndGet());
        }
        userTable.put(user.getId(), user);
        return user;
    }

    public static SignUpRequestDto signUp(String email) {
        SignUpRequestDto request = new SignUpRequestDto();
        request.setName(" Maria da Silva ");
        request.setEmail(email);
        request.setPassword("secret123");
        request.setDocument(CPF);
        request.setPhone("12999998888");
        request.setBirthDate(LocalDate.of(1990, 5, 20));
        request.setPostalCode("12090-002");
        request.setNumber("100");
        request.setComplement("Apto 12");
        request.setAcceptedTermsVersion("1.0");
        return request;
    }

    public UserEntity operatorUser(String email) {
        UserEntity user = new UserEntity();
        user.setName("Operador");
        user.setEmail(email);
        user.setCreatedAt(NOW);
        user.setUpdatedAt(NOW);
        return store(user);
    }

    public UserEntity pendingUser(String email, String cpf) {
        UserEntity user = UserEntity.pendingCustomer(Cpf.of(cpf), "1.0", NOW);
        user.setName("Cliente");
        user.setEmail(email);
        return store(user);
    }

    /*Body of the last email*/
    public String lastEmailBody() {
        org.mockito.ArgumentCaptor<String> body = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(mailer, atLeastOnce()).send(anyString(), any(), body.capture());
        return body.getValue();
    }

    /*Token sent in the last verification email ("Token: <value>" line)*/
    public String lastEmailedToken() {
        org.mockito.ArgumentCaptor<String> body = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(mailer, atLeastOnce()).send(anyString(), any(), body.capture());
        String text = body.getValue();
        int start = text.indexOf("Token: ") + "Token: ".length();
        return text.substring(start, text.indexOf('\n', start));
    }

    public static class MutableClock extends Clock {
        private Instant instant;

        MutableClock(Instant instant) {
            this.instant = instant;
        }

        public void advanceSeconds(long seconds) {
            instant = instant.plusSeconds(seconds);
        }

        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return instant;
        }
    }
}
