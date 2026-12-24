package ma.atlasrh.controller;

import jakarta.validation.Valid;
import ma.atlasrh.dto.request.LoginRequest;
import ma.atlasrh.dto.request.RegisterRequest;
import ma.atlasrh.dto.response.LoginResponse;
import ma.atlasrh.dto.response.RegisterResponse;
import ma.atlasrh.service.AuthService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public RegisterResponse register(@Valid @RequestBody RegisterRequest request) {
        return authService.register(request);
    }
}
