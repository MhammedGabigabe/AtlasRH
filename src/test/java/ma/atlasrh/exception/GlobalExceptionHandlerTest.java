package ma.atlasrh.exception;

import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.InvalidDataAccessApiUsageException;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;

class GlobalExceptionHandlerTest {
    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();
    private HttpServletRequest request() { MockHttpServletRequest request = new MockHttpServletRequest("GET", "/test"); return request; }

    @Test void shouldMapBusinessErrorsToExpectedHttpStatuses() {
        assertThat(handler.handleResourceNotFound(new ResourceNotFoundException("x"), request()).getStatusCode().value()).isEqualTo(404);
        assertThat(handler.handleDuplicateResource(new DuplicateResourceException("x"), request()).getStatusCode().value()).isEqualTo(409);
        assertThat(handler.handleConflict(new ConflictException("x"), request()).getStatusCode().value()).isEqualTo(409);
        assertThat(handler.handleBadRequest(new BadRequestException("x"), request()).getStatusCode().value()).isEqualTo(400);
    }

    @Test void shouldMapDataIntegrityAndUnexpectedErrors() {
        assertThat(handler.handleDataIntegrityViolation(new DataIntegrityViolationException("x"), request()).getStatusCode().value()).isEqualTo(409);
        assertThat(handler.handleUnexpectedException(new IllegalStateException("x"), request()).getStatusCode().value()).isEqualTo(500);
        assertThat(handler.handleInvalidDataAccessApiUsage(new InvalidDataAccessApiUsageException("x"), request()).getStatusCode().value()).isEqualTo(500);
    }
}
