package ma.atlasrh.service;

import ma.atlasrh.dto.request.LoginRequest;
import ma.atlasrh.dto.request.RegisterRequest;
import ma.atlasrh.dto.response.LoginResponse;
import ma.atlasrh.dto.response.RegisterResponse;

public interface AuthService {
    LoginResponse login(LoginRequest request);

    RegisterResponse register(RegisterRequest request);
}
