package pe.incubadora.backend.utils;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.util.Arrays;

public class EnumValidator implements ConstraintValidator<ValidEnum, String> {
    private Class<? extends Enum<?>> enumClass;

    @Override
    public void initialize(ValidEnum constraintAnnotation) {
        this.enumClass = constraintAnnotation.enumClass();
    }

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        if (value == null) return true; // Nulls are handled by @NotNull
        // Check if the value matches any value in the enum
        boolean isValid = Arrays.stream(enumClass.getEnumConstants())
            .anyMatch(e -> e.name().equals(value));

        if (!isValid) {
            // This is where we handle the invalid value and can return an error message
            context.buildConstraintViolationWithTemplate(context.getDefaultConstraintMessageTemplate())
                .addConstraintViolation()
                .disableDefaultConstraintViolation();
        }

        return isValid;
    }
}
