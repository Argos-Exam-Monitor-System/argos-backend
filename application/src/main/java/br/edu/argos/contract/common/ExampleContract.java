package br.edu.argos.contract.common;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.context.annotation.Profile;

/**
 * Controller de exemplo do contrato (SPEC-006, Opção A). Só existe nos profiles {@code local} e
 * {@code test}: fora deles, a rota ainda não implementada responde 404 em vez de devolver dados
 * fictícios (SPEC-007, revisão 1.1.0). A tarefa dona remove a anotação ao trocar o exemplo pela
 * regra real.
 */
@Documented
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Profile({"local", "test"})
public @interface ExampleContract {}
