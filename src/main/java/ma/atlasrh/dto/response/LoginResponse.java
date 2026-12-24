package ma.atlasrh.dto.response;

public record LoginResponse(String token, String tokenType) {
    @Override
    public String toString() {
        return "LoginResponse[redacted]";
    }
}
