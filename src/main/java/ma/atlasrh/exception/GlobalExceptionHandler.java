package ma.atlasrh.exception;

import jakarta.servlet.http.HttpServletRequest;
import org.hibernate.query.sqm.PathElementException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.InvalidDataAccessApiUsageException;
import org.springframework.data.core.PropertyReferenceException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authorization.AuthorizationDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.bind.MissingRequestHeaderException;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;


@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleResourceNotFound(ResourceNotFoundException ex,
                                                                HttpServletRequest request) {
        log.warn("Ressource introuvable : {}", ex.getMessage());
        return buildError(HttpStatus.NOT_FOUND, ex.getMessage(), request, null);
    }

    @ExceptionHandler(DuplicateResourceException.class)
    public ResponseEntity<ErrorResponse> handleDuplicateResource(DuplicateResourceException ex,
                                                                 HttpServletRequest request) {
        log.warn("Valeur déjà utilisée : {}", ex.getMessage());
        return buildError(HttpStatus.CONFLICT, ex.getMessage(), request, null);
    }

    @ExceptionHandler(ConflictException.class)
    public ResponseEntity<ErrorResponse> handleConflict(ConflictException ex,
                                                        HttpServletRequest request) {
        log.warn("Conflit métier : {}", ex.getMessage());
        return buildError(HttpStatus.CONFLICT, ex.getMessage(), request, null);
    }

    @ExceptionHandler(BadRequestException.class)
    public ResponseEntity<ErrorResponse> handleBadRequest(BadRequestException ex,
                                                          HttpServletRequest request) {
        log.warn("Requête invalide : {}", ex.getMessage());
        return buildError(HttpStatus.BAD_REQUEST, ex.getMessage(), request, null);
    }

    @ExceptionHandler(BadCredentialsException.class)
    public ResponseEntity<ErrorResponse> handleBadCredentials(BadCredentialsException ex,
                                                              HttpServletRequest request) {
        return buildError(HttpStatus.UNAUTHORIZED, "Identifiants incorrects.", request, null);
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ErrorResponse> handleAuthentication(AuthenticationException ex,
                                                              HttpServletRequest request) {
        log.warn("Accès non authentifié à {}", request.getRequestURI());
        return buildError(HttpStatus.UNAUTHORIZED,
                "Authentification requise : token manquant ou invalide.",
                request, null);
    }

    @ExceptionHandler(AuthorizationDeniedException.class)
    public ResponseEntity<ErrorResponse> handleAuthorizationDenied(AuthorizationDeniedException ex,
                                                                    HttpServletRequest request) {
        log.warn("Accès interdit à {}", request.getRequestURI());
        return buildError(HttpStatus.FORBIDDEN,
                "Vous n'avez pas les droits nécessaires pour cette opération.",
                request, null);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidation(MethodArgumentNotValidException ex,
                                                          HttpServletRequest request) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();

        for (FieldError fieldError : ex.getBindingResult().getFieldErrors()) {
            String message = fieldError.getDefaultMessage();
            if (message == null) {
                message = "Valeur invalide";
            }

            if (!fieldErrors.containsKey(fieldError.getField())) {
                fieldErrors.put(fieldError.getField(), message);
            }
        }

        log.warn("Validation échouée : {}", fieldErrors);
        return buildError(HttpStatus.BAD_REQUEST, "Les données envoyées sont invalides.", request, fieldErrors);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleMessageNotReadable(HttpMessageNotReadableException ex,
                                                                  HttpServletRequest request) {
        log.warn("Corps de requête illisible : {}", ex.getMostSpecificCause().getMessage());
        return buildError(HttpStatus.BAD_REQUEST,
                "Le corps de la requête est invalide ou mal formé (JSON, énumération ou date incorrecte).",
                request, null);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> handleTypeMismatch(MethodArgumentTypeMismatchException ex,
                                                            HttpServletRequest request) {
        String message = "Le paramètre '" + ex.getName() + "' a une valeur invalide : " + ex.getValue();
        log.warn(message);
        return buildError(HttpStatus.BAD_REQUEST, message, request, null);
    }

    @ExceptionHandler(MissingRequestHeaderException.class)
    public ResponseEntity<ErrorResponse> handleMissingRequestHeader(MissingRequestHeaderException ex,
                                                                     HttpServletRequest request) {
        String message = "L'en-tête obligatoire '" + ex.getHeaderName() + "' est manquant.";
        log.warn(message);
        return buildError(HttpStatus.BAD_REQUEST, message, request, null);
    }

    @ExceptionHandler(PropertyReferenceException.class)
    public ResponseEntity<ErrorResponse> handleUnknownSortProperty(PropertyReferenceException ex,
                                                                   HttpServletRequest request) {
        String message = "Le champ de tri '" + ex.getPropertyName() + "' n'existe pas.";
        log.warn(message);
        return buildError(HttpStatus.BAD_REQUEST, message, request, null);
    }

    @ExceptionHandler(InvalidDataAccessApiUsageException.class)
    public ResponseEntity<ErrorResponse> handleInvalidDataAccessApiUsage(InvalidDataAccessApiUsageException ex,
                                                                         HttpServletRequest request) {
        PathElementException pathException = findPathElementException(ex);
        if (pathException != null) {
            String message = buildUnknownSortMessage(pathException);
            log.warn(message);
            return buildError(HttpStatus.BAD_REQUEST, message, request, null);
        }
        return handleUnexpectedException(ex, request);
    }

    private PathElementException findPathElementException(Throwable exception) {
        Throwable current = exception;

        while (current != null) {
            if (current instanceof PathElementException pathException) {
                return pathException;
            }
            current = current.getCause();
        }

        return null;
    }

    private String buildUnknownSortMessage(PathElementException exception) {
        String defaultMessage = "Le champ de tri demandé n'existe pas.";
        String exceptionMessage = exception.getMessage();

        if (exceptionMessage == null) {
            return defaultMessage;
        }

        int firstQuote = exceptionMessage.indexOf('\'');
        int secondQuote = exceptionMessage.indexOf('\'', firstQuote + 1);

        if (firstQuote >= 0 && secondQuote > firstQuote) {
            String propertyName = exceptionMessage.substring(firstQuote + 1, secondQuote);
            return "Le champ de tri '" + propertyName + "' n'existe pas.";
        }

        return defaultMessage;
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponse> handleDataIntegrityViolation(DataIntegrityViolationException ex,
                                                                      HttpServletRequest request) {
        log.warn("Violation d'intégrité des données : {}", ex.getMostSpecificCause().getMessage());
        return buildError(HttpStatus.CONFLICT,
                "L'opération viole une contrainte d'intégrité des données.",
                request, null);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleUnexpectedException(Exception ex,
                                                                   HttpServletRequest request) {
        log.error("Erreur interne inattendue", ex);
        return buildError(HttpStatus.INTERNAL_SERVER_ERROR,
                "Une erreur interne est survenue.",
                request, null);
    }

    private ResponseEntity<ErrorResponse> buildError(HttpStatus status,
                                                     String message,
                                                     HttpServletRequest request,
                                                     Map<String, String> errors) {
        ErrorResponse body = new ErrorResponse(
                LocalDateTime.now(),
                status.value(),
                status.getReasonPhrase(),
                message,
                request.getRequestURI(),
                errors);
        return ResponseEntity.status(status).body(body);
    }
}
