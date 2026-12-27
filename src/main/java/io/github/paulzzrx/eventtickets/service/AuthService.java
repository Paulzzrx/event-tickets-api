package io.github.paulzzrx.eventtickets.service;

import io.github.paulzzrx.eventtickets.dto.LoginRequest;
import io.github.paulzzrx.eventtickets.dto.LoginResponse;
import io.github.paulzzrx.eventtickets.dto.RegisterRequest;
import io.github.paulzzrx.eventtickets.dto.UserResponse;
import io.github.paulzzrx.eventtickets.entity.Role;
import io.github.paulzzrx.eventtickets.entity.User;
import io.github.paulzzrx.eventtickets.exception.ConflictException;
import io.github.paulzzrx.eventtickets.repository.UserRepository;
import io.github.paulzzrx.eventtickets.security.JwtService;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Locale;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final Clock clock;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder,
                       JwtService jwtService, Clock clock) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.clock = clock;
    }

    /** Everyone who registers is a USER. Admins are created by the seed migration. */
    @Transactional
    public UserResponse register(RegisterRequest request) {
        String email = normalize(request.email());
        if (userRepository.existsByEmail(email)) {
            throw new ConflictException("Email is already registered");
        }
        String hash = passwordEncoder.encode(request.password());
        User user = new User(request.name().trim(), email, hash, Role.USER, LocalDateTime.now(clock));
        return UserResponse.from(userRepository.save(user));
    }

    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        User user = userRepository.findByEmail(normalize(request.email()))
                .orElseThrow(() -> new BadCredentialsException("Invalid email or password"));

        // BCrypt hashes the typed password with the salt stored in the hash and compares.
        if (!passwordEncoder.matches(request.password(), user.getPassword())) {
            throw new BadCredentialsException("Invalid email or password");
        }

        String token = jwtService.generateToken(user);
        return new LoginResponse(token, "Bearer", jwtService.getExpirationSeconds());
    }

    private static String normalize(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
