package com.medicareplus.controller;

import com.medicareplus.exception.ApiException;
import com.medicareplus.model.User;
import com.medicareplus.repository.UserRepository;
import com.medicareplus.security.AuthUser;
import com.medicareplus.security.JwtService;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    record RegisterRequest(String name, String email, String password) {}
    record LoginRequest(String email, String password) {}

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final JwtService jwt;

    public AuthController(UserRepository users, PasswordEncoder encoder, JwtService jwt) {
        this.users = users;
        this.encoder = encoder;
        this.jwt = jwt;
    }

    // POST /api/auth/register  -> create a customer account
    @PostMapping("/register")
    public ResponseEntity<Map<String, Object>> register(@RequestBody RegisterRequest req) {
        String name = req.name() == null ? "" : req.name().trim();
        String email = req.email() == null ? "" : req.email().trim().toLowerCase();
        String password = req.password() == null ? "" : req.password();

        if (name.length() < 2) throw new ApiException(400, "Please enter your name.");
        if (!email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) throw new ApiException(400, "Please enter a valid email.");
        if (password.length() < 8) throw new ApiException(400, "Password must be at least 8 characters.");
        if (users.existsByEmail(email)) {
            throw new ApiException(409, "An account with this email already exists. Please log in.");
        }

        User user = new User();
        user.setName(name);
        user.setEmail(email);
        user.setPasswordHash(encoder.encode(password)); // scrambled, never the real password
        user.setRole("customer");
        users.save(user);
        return ResponseEntity.status(201).body(Map.of("token", jwt.createToken(user), "user", publicUser(user)));
    }

    // POST /api/auth/login
    @PostMapping("/login")
    public Map<String, Object> login(@RequestBody LoginRequest req) {
        String email = req.email() == null ? "" : req.email().trim().toLowerCase();
        String password = req.password() == null ? "" : req.password();
        User user = users.findByEmail(email).orElse(null);
        if (user == null || !encoder.matches(password, user.getPasswordHash())) {
            throw new ApiException(401, "Wrong email or password.");
        }
        return Map.of("token", jwt.createToken(user), "user", publicUser(user));
    }

    // GET /api/auth/me  -> who is logged in
    @GetMapping("/me")
    public Map<String, Object> me(@AuthenticationPrincipal AuthUser me) {
        User user = users.findById(me.id()).orElseThrow(() -> new ApiException(401, "Account not found."));
        return Map.of("user", publicUser(user));
    }

    private Map<String, Object> publicUser(User u) {
        return Map.of("id", u.getId(), "name", u.getName(), "email", u.getEmail(), "role", u.getRole());
    }
}