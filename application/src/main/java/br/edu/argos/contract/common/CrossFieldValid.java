package br.edu.argos.contract.common;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Aplica as {@link CrossFieldRules} do record anotado (SPEC-007, seção 7.8). */
@Documented
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = CrossFieldValid.Validator.class)
public @interface CrossFieldValid {

  String message() default "regra entre campos não atendida";

  Class<?>[] groups() default {};

  Class<? extends Payload>[] payload() default {};

  /** Reporta cada regra violada no campo indicado. */
  class Validator implements ConstraintValidator<CrossFieldValid, CrossFieldRules> {

    @Override
    public boolean isValid(CrossFieldRules value, ConstraintValidatorContext context) {
      if (value == null) {
        return true;
      }
      var violations = value.crossFieldViolations();
      if (violations.isEmpty()) {
        return true;
      }
      context.disableDefaultConstraintViolation();
      violations.forEach(
          (field, message) -> {
            // As mensagens são constantes do código, sem expressões de interpolação.
            var builder = context.buildConstraintViolationWithTemplate(message);
            if (field.isEmpty()) {
              builder.addConstraintViolation();
            } else {
              builder.addPropertyNode(field).addConstraintViolation();
            }
          });
      return false;
    }
  }
}
