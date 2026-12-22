package ma.atlasrh.service;

import ma.atlasrh.dto.request.RegisterRequest;
import ma.atlasrh.dto.response.RegisterResponse;

public interface AuthService {
    RegisterResponse register(RegisterRequest request);
}
