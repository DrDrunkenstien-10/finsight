package com.ajadhav.finsight.auth.validator;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.util.Optional;

/** Reports the specific {@link PasswordRule} violation as the message. */
public class ValidPasswordValidator implements ConstraintValidator<ValidPassword, String> {

	@Override
	public boolean isValid(String password, ConstraintValidatorContext context) {
		if (password == null) {
			return true; // @NotNull reports this.
		}
		Optional<String> violation = PasswordRule.violation(password);
		violation.ifPresent(message -> {
			context.disableDefaultConstraintViolation();
			context.buildConstraintViolationWithTemplate(message).addConstraintViolation();
		});
		return violation.isEmpty();
	}

}
