package br.edu.argos.auth.api;

/**
 * Assinatura ES256 com a chave da API, publicada no JWKS (API-Q-07; SPEC-014, seção 7.4). A chave
 * privada é segredo do ambiente e nunca sai do módulo {@code auth}.
 */
public interface ApiSigner {

  /** Assina os bytes informados com a chave vigente. */
  ApiSignature sign(byte[] content);

  /** Id da chave vigente no JWKS. */
  String kid();

  /** A assinatura em base64url confere com os bytes e com a chave vigente. */
  boolean verify(byte[] content, String signature);
}
