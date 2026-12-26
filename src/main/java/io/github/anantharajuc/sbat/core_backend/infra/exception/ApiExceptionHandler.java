package io.github.anantharajuc.sbat.core_backend.infra.exception;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;

import org.springframework.data.core.PropertyReferenceException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.InternalAuthenticationServiceException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import lombok.extern.log4j.Log4j2;

/**
 * Maps exceptions thrown by REST controllers to RFC 9457 problem details. Thymeleaf pages keep using the
 * regular error page.
 */
@Log4j2
@RestControllerAdvice(annotations=RestController.class)
public class ApiExceptionHandler extends ResponseEntityExceptionHandler
{
	/** A field that failed validation. The rejected value is left out, it may be a password. */
	record InvalidField(String field, String message)
	{
	}

	@Override
	protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException exception, HttpHeaders headers,
			HttpStatusCode status, WebRequest request)
	{
		List<InvalidField> errors = exception.getBindingResult().getFieldErrors().stream()
				.map(error -> new InvalidField(error.getField(), Objects.requireNonNullElse(error.getDefaultMessage(), "is invalid")))
				.sorted(Comparator.comparing(InvalidField::field).thenComparing(InvalidField::message))
				.toList();

		ProblemDetail problem = exception.getBody();
		problem.setProperty("errors", errors);

		return handleExceptionInternal(exception, problem, headers, status, request);
	}

	@ExceptionHandler(AuthenticationException.class)
	public ProblemDetail handleAuthentication(AuthenticationException exception)
	{
		return ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, exception.getMessage());
	}

	/** Spring Security wraps a failing database in this, whose message is that of the database, SQL statement included. */
	@ExceptionHandler(InternalAuthenticationServiceException.class)
	public ProblemDetail handleBrokenAuthentication(InternalAuthenticationServiceException exception)
	{
		log.error("Sign in failed", exception);
		return ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR, "Signing in is not possible right now.");
	}

	@ExceptionHandler(AccessDeniedException.class)
	public ProblemDetail handleAccessDenied(AccessDeniedException exception)
	{
		return ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, "Access Denied");
	}

	@ExceptionHandler(ResourceNotFoundException.class)
	public ProblemDetail handleNotFound(ResourceNotFoundException exception)
	{
		return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, exception.getMessage());
	}

	@ExceptionHandler(DataIntegrityViolationException.class)
	public ProblemDetail handleDataIntegrityViolation(DataIntegrityViolationException exception)
	{
		log.info("Data integrity violation: {}", exception.getMostSpecificCause().getMessage());

		return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "The request conflicts with existing data.");
	}

	/** A {@code sort} parameter naming a property that does not exist. */
	@ExceptionHandler(PropertyReferenceException.class)
	public ProblemDetail handleUnknownProperty(PropertyReferenceException exception)
	{
		return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Unknown property: " + exception.getPropertyName());
	}

	@ExceptionHandler(OtherExceptions.class)
	public ProblemDetail handleOther(OtherExceptions exception)
	{
		return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, exception.getMessage());
	}
}
