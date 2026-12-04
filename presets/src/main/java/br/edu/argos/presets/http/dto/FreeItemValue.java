package br.edu.argos.presets.http.dto;

import br.edu.argos.presets.http.dto.SharedSchemas.FreeItemType;
import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Formato do valor do item livre conforme o tipo (RF-08; Proposta da SPEC-010, seção 7.3): {@code
 * program} é o nome de um executável {@code .exe}, sem caminho; {@code domain_url} é um domínio ou
 * uma URL {@code http}/{@code https}. Valor ausente ou em branco fica com as demais regras do
 * campo.
 */
@Documented
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = FreeItemValue.Validator.class)
public @interface FreeItemValue {

  String PROGRAM_MESSAGE = "informe o nome de um programa .exe, sem caminho";
  String DOMAIN_URL_MESSAGE = "informe um domínio ou uma URL http ou https";

  String message() default "valor inválido para o tipo do item livre";

  Class<?>[] groups() default {};

  Class<? extends Payload>[] payload() default {};

  class Validator implements ConstraintValidator<FreeItemValue, PresetDtos.FreeItem> {

    private static final Pattern PROGRAM = Pattern.compile("[^\\\\/:*?\"<>|]+\\.exe");
    private static final Pattern HOST =
        Pattern.compile(
            "(?=.{1,253}$)([a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?\\.)+[a-z]([a-z0-9-]{0,61}[a-z0-9])?");

    @Override
    public boolean isValid(PresetDtos.FreeItem item, ConstraintValidatorContext context) {
      if (item == null || item.type() == null || item.value() == null || item.value().isBlank()) {
        return true;
      }
      var value = item.value().strip();
      var valid = item.type() == FreeItemType.program ? isProgram(value) : isDomainOrUrl(value);
      if (!valid) {
        context.disableDefaultConstraintViolation();
        context
            .buildConstraintViolationWithTemplate(
                item.type() == FreeItemType.program ? PROGRAM_MESSAGE : DOMAIN_URL_MESSAGE)
            .addPropertyNode("value")
            .addConstraintViolation();
      }
      return valid;
    }

    static boolean isProgram(String value) {
      return PROGRAM.matcher(value.toLowerCase(Locale.ROOT)).matches();
    }

    /** Domínio ({@code exemplo.com}), domínio com caminho ou URL {@code http}/{@code https}. */
    static boolean isDomainOrUrl(String value) {
      var lower = value.toLowerCase(Locale.ROOT);
      var hasScheme = lower.contains("://");
      if (hasScheme && !lower.startsWith("http://") && !lower.startsWith("https://")) {
        return false;
      }
      try {
        var uri = new URI(hasScheme ? value : "https://" + value);
        return uri.getHost() != null
            && uri.getUserInfo() == null
            && HOST.matcher(uri.getHost().toLowerCase(Locale.ROOT)).matches();
      } catch (URISyntaxException exception) {
        return false;
      }
    }
  }
}
