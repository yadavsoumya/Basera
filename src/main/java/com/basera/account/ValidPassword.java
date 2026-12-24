package com.basera.account;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.nio.charset.StandardCharsets;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;

/** BCrypt cannot hash more than 72 bytes, and a byte limit is not something {@code @Size} can check. */
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = ValidPassword.Validator.class)
@interface ValidPassword {

	String message() default "Use at least 8 characters, and no more than 72";

	Class<?>[] groups() default {};

	Class<? extends Payload>[] payload() default {};

	class Validator implements ConstraintValidator<ValidPassword, String> {

		@Override
		public boolean isValid(String password, ConstraintValidatorContext context) {
			return password != null && password.length() >= 8
					&& password.getBytes(StandardCharsets.UTF_8).length <= 72;
		}

	}

}
