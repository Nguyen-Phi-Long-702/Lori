package com.example.lori.security;

import com.example.lori.entity.User;
import com.example.lori.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static com.example.lori.support.ApiAssertions.assertApiException;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PremiumAspectTest {

    private final UserRepository userRepository = mock(UserRepository.class);
    private final PremiumAspect aspect = new PremiumAspect(userRepository);
    private final UUID userId = UUID.randomUUID();

    // SecurityContextHolder la bien static: don sau moi test de khong anh huong test khac
    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void noAuthenticationIs401() {
        assertApiException(() -> aspect.requirePremium(), HttpStatus.UNAUTHORIZED, "Authentication required");
    }

    @Test
    void aPrincipalThatIsNotAUserIdIs401() {
        loginAs("anonymousUser");

        assertApiException(() -> aspect.requirePremium(), HttpStatus.UNAUTHORIZED, "Authentication required");
    }

    @Test
    void anUnknownUserIs401() {
        loginAs(userId);
        when(userRepository.findById(userId)).thenReturn(Optional.empty());

        assertApiException(() -> aspect.requirePremium(), HttpStatus.UNAUTHORIZED, "User not found");
    }

    @Test
    void aFreeUserIs403PremiumRequired() {
        loginAs(userId);
        givenUser(false, null);

        assertApiException(() -> aspect.requirePremium(), HttpStatus.FORBIDDEN, PremiumAspect.PREMIUM_REQUIRED);
    }

    @Test
    void lifetimePremiumPasses() {
        loginAs(userId);
        givenUser(true, null);

        assertThatCode(() -> aspect.requirePremium()).doesNotThrowAnyException();
    }

    @Test
    void premiumWithAFutureExpiryPasses() {
        loginAs(userId);
        givenUser(true, Instant.now().plus(Duration.ofDays(1)));

        assertThatCode(() -> aspect.requirePremium()).doesNotThrowAnyException();
    }

    @Test
    void premiumPastItsExpiryIsBlockedEvenIfTheExpiryJobHasNotRun() {
        loginAs(userId);
        givenUser(true, Instant.now().minus(Duration.ofMinutes(1)));

        assertApiException(() -> aspect.requirePremium(), HttpStatus.FORBIDDEN, PremiumAspect.PREMIUM_REQUIRED);
    }

    @Test
    void aFutureExpiryWithoutThePremiumFlagIsBlocked() {
        loginAs(userId);
        givenUser(false, Instant.now().plus(Duration.ofDays(1)));

        assertApiException(() -> aspect.requirePremium(), HttpStatus.FORBIDDEN, PremiumAspect.PREMIUM_REQUIRED);
    }

    private void loginAs(Object principal) {
        SecurityContextHolder.getContext()
                .setAuthentication(new UsernamePasswordAuthenticationToken(principal, null, List.of()));
    }

    // Tao user va cho userRepository tim thay no theo id
    private void givenUser(boolean premium, Instant premiumExpiresAt) {
        User user = new User();
        user.setId(userId);
        user.setPremium(premium);
        user.setPremiumExpiresAt(premiumExpiresAt);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
    }
}
