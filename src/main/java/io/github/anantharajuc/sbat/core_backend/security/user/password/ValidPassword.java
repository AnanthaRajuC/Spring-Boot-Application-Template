package io.github.anantharajuc.sbat.core_backend.security.user.password;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.nio.charset.StandardCharsets;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;

/**
 * The length rules for a password a user chooses. BCrypt reads at most 72 bytes and refuses anything longer, and a
 * character outside of ASCII takes more than one byte.
 */
@Documented
@Constraint(validatedBy=ValidPassword.Validator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
public @interface ValidPassword
{
	int MINIMUM = 8;
	int MAXIMUM_BYTES = 72;

	String message() default "must be at least {min} characters and at most 72 bytes long";

	/** Shortest password accepted, 0 to check only the upper limit. */
	int min() default MINIMUM;

	Class<?>[] groups() default {};

	Class<? extends Payload>[] payload() default {};

	class Validator implements ConstraintValidator<ValidPassword, String>
	{
		private int minimum;

		/** The same rule for code that checks a password outside of bean validation, such as the web forms. */
		public static boolean accepts(String password, int minimum)
		{
			return password.length() >= minimum && password.getBytes(StandardCharsets.UTF_8).length <= MAXIMUM_BYTES;
		}

		@Override
		public void initialize(ValidPassword constraint)
		{
			minimum = constraint.min();
		}

		@Override
		public boolean isValid(String password, ConstraintValidatorContext context)
		{
			// A missing password is reported by @NotBlank.
			return password == null || accepts(password, minimum);
		}
	}
}
