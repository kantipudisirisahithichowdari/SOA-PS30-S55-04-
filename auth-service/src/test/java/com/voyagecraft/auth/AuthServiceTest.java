package com.voyagecraft.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import com.voyagecraft.auth.dto.AuthResponse;
import com.voyagecraft.auth.dto.LoginRequest;
import com.voyagecraft.auth.dto.RegisterRequest;
import com.voyagecraft.auth.entity.User;
import com.voyagecraft.auth.exception.EmailAlreadyExistsException;
import com.voyagecraft.auth.exception.InvalidCredentialsException;
import com.voyagecraft.auth.repository.UserRepository;
import com.voyagecraft.auth.security.JwtUtil;
import com.voyagecraft.auth.service.AuthService;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    private JwtUtil jwtUtil;

    private AuthService authService;

    @BeforeEach
    void setUp() {
        jwtUtil = new JwtUtil();
        ReflectionTestUtils.setField(jwtUtil, "secret", "VoyageCraftSuperSecretKeyForJWT2026Secure");
        ReflectionTestUtils.setField(jwtUtil, "expiration", 86400000L);
        authService = new AuthService(userRepository, passwordEncoder, jwtUtil);
    }

    @Test
    void registerSuccessGeneratesJwtWithUserRole() {
        RegisterRequest req = new RegisterRequest();
        req.setName("Siri");
        req.setEmail("siri@voyagecraft.com");
        req.setPassword("secret123");

        when(userRepository.existsByEmail("siri@voyagecraft.com")).thenReturn(false);
        when(passwordEncoder.encode("secret123")).thenReturn("hashed");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(10L);
            return u;
        });

        AuthResponse response = authService.register(req);

        assertThat(response.getToken()).isNotBlank();
        assertThat(response.getRole()).isEqualTo("USER");
        assertThat(response.getEmail()).isEqualTo("siri@voyagecraft.com");
        assertThat(jwtUtil.isTokenValid(response.getToken())).isTrue();
        assertThat(jwtUtil.extractRole(response.getToken())).isEqualTo("USER");
        assertThat(jwtUtil.extractUserId(response.getToken())).isEqualTo(10L);
        verify(userRepository).save(any(User.class));
    }

    @Test
    void registerDuplicateEmailThrowsConflictException() {
        RegisterRequest req = new RegisterRequest();
        req.setName("Siri");
        req.setEmail("siri@voyagecraft.com");
        req.setPassword("secret123");

        when(userRepository.existsByEmail("siri@voyagecraft.com")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(req))
                .isInstanceOf(EmailAlreadyExistsException.class)
                .hasMessage("Email already registered");
    }

    @Test
    void loginWithValidCredentialsReturnsJwt() {
        User user = new User("Siri", "siri@voyagecraft.com", "hashed", "ADMIN");
        user.setId(1L);

        LoginRequest req = new LoginRequest();
        req.setEmail("siri@voyagecraft.com");
        req.setPassword("secret123");

        when(userRepository.findByEmail("siri@voyagecraft.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("secret123", "hashed")).thenReturn(true);

        AuthResponse res = authService.login(req);

        assertThat(res.getMessage()).isEqualTo("Login successful");
        assertThat(res.getRole()).isEqualTo("ADMIN");
        assertThat(jwtUtil.extractEmail(res.getToken())).isEqualTo("siri@voyagecraft.com");
    }

    @Test
    void loginWithWrongPasswordThrowsInvalidCredentials() {
        User user = new User("Siri", "siri@voyagecraft.com", "hashed", "USER");
        LoginRequest req = new LoginRequest();
        req.setEmail("siri@voyagecraft.com");
        req.setPassword("wrong");

        when(userRepository.findByEmail("siri@voyagecraft.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong", "hashed")).thenReturn(false);

        assertThatThrownBy(() -> authService.login(req))
                .isInstanceOf(InvalidCredentialsException.class);
    }

    @Test
    void expiredJwtIsDetectedProperly() {
        JwtUtil shortLived = new JwtUtil();
        ReflectionTestUtils.setField(shortLived, "secret", "VoyageCraftSuperSecretKeyForJWT2026Secure");
        ReflectionTestUtils.setField(shortLived, "expiration", -1000L);

        String expiredToken = shortLived.generateToken(1L, "expired@voyagecraft.com", "USER");

        assertThat(shortLived.isTokenValid(expiredToken)).isFalse();
        assertThat(shortLived.isTokenExpired(expiredToken)).isTrue();
    }
}

