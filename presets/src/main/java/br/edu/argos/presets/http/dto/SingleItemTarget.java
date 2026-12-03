package br.edu.argos.presets.http.dto;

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
 * Exatamente um alvo por item: {@code catalog_item_id} ou {@code free_item} (DER-010; SPEC-006,
 * seção 7.9). O erro é reportado no próprio item, como no contrato da T05.
 */
@Documented
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = SingleItemTarget.Validator.class)
public @interface SingleItemTarget {

  String message() default "informe exatamente um entre catalog_item_id e free_item";

  Class<?>[] groups() default {};

  Class<? extends Payload>[] payload() default {};

  class Validator implements ConstraintValidator<SingleItemTarget, PresetDtos.PresetItemRequest> {

    @Override
    public boolean isValid(PresetDtos.PresetItemRequest item, ConstraintValidatorContext context) {
      return item == null || (item.catalogItemId() == null) != (item.freeItem() == null);
    }
  }
}
