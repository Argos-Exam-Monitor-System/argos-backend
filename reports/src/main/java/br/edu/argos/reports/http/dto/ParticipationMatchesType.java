package br.edu.argos.reports.http.dto;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * {@code participation_id} é obrigatório no relatório individual e não se aplica ao geral (DER-011;
 * SPEC-022, seção 7.2, Q-03). O erro é reportado no campo {@code participation_id}, como no
 * contrato da T05.
 */
@Documented
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = ParticipationMatchesType.Validator.class)
public @interface ParticipationMatchesType {

  String REQUIRED = "é obrigatório no relatório individual";
  String NOT_APPLICABLE = "não se aplica ao relatório geral";

  String message() default REQUIRED;

  Class<?>[] groups() default {};

  Class<? extends Payload>[] payload() default {};

  class Validator
      implements ConstraintValidator<ParticipationMatchesType, ReportDtos.ReportRequest> {

    @Override
    public boolean isValid(ReportDtos.ReportRequest request, ConstraintValidatorContext context) {
      if (request == null || request.type() == null) {
        return true;
      }
      String violation = null;
      if (request.type() == SharedSchemas.ReportType.individual
          && request.participationId() == null) {
        violation = REQUIRED;
      } else if (request.type() == SharedSchemas.ReportType.general
          && request.participationId() != null) {
        violation = NOT_APPLICABLE;
      }
      if (violation == null) {
        return true;
      }
      context.disableDefaultConstraintViolation();
      context
          .buildConstraintViolationWithTemplate(violation)
          .addPropertyNode("participationId")
          .addConstraintViolation();
      return false;
    }
  }
}
