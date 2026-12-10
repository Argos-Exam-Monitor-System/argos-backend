package br.edu.argos.auth.api;

/**
 * Emissão do token da prova: JWT ES256 com o {@code kid} no JWKS, que o Serviço de Evidências
 * valida com a chave pública (BCK-B6, API-Q-07; SPEC-014, seção 7.5).
 */
public interface ProofTokenIssuer {

  /**
   * JWT compacto com as claims {@code iss}, {@code aud}, {@code jti}, {@code iat}, {@code exp},
   * {@code session_id}, {@code participation_id} e {@code connection_id}.
   */
  String issue(ProofTokenRequest request);
}
