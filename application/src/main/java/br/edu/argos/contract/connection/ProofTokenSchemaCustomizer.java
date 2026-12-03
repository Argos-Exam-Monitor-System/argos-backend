package br.edu.argos.contract.connection;

import br.edu.argos.contract.connection.ConnectionDtos.ProofTokenClaims;
import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.oas.models.OpenAPI;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Publica o payload do token da prova no documento (SPEC-006). Nenhuma rota da API recebe ou
 * devolve esse objeto, então o springdoc não o incluiria sozinho; quem o usa é o Serviço de
 * Evidências, para validar o token e montar a chave do print.
 */
@Component
@ConditionalOnProperty(name = "springdoc.api-docs.enabled", havingValue = "true")
class ProofTokenSchemaCustomizer implements OpenApiCustomizer {

  @Override
  public void customise(OpenAPI openApi) {
    ModelConverters.getInstance()
        .read(ProofTokenClaims.class)
        .forEach((name, schema) -> openApi.getComponents().addSchemas(name, schema));
  }
}
