package br.edu.argos.auth.security.signing;

import br.edu.argos.auth.api.ProofTokenIssuer;
import br.edu.argos.auth.api.ProofTokenRequest;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.ECDSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.util.Date;
import java.util.UUID;

/**
 * Token da prova em JWT ES256 (BCK-B6; SPEC-006, seção 7.8; SPEC-014, seção 7.5). Claims {@code iss
 * = argos-api}, {@code aud = argos-evidence}, {@code jti}, {@code iat}, {@code exp}, {@code
 * session_id}, {@code participation_id} e {@code connection_id}; cabeçalho com o {@code kid} do
 * JWKS.
 */
final class JwtProofTokens implements ProofTokenIssuer {

  static final String ISSUER = "argos-api";
  static final String AUDIENCE = "argos-evidence";

  private final ApiSigningKey key;
  private final ECDSASigner signer;

  JwtProofTokens(ApiSigningKey key) {
    this.key = key;
    try {
      this.signer = new ECDSASigner(key.signingJwk());
    } catch (JOSEException exception) {
      throw new IllegalStateException("Chave da API inválida para ES256.", exception);
    }
  }

  @Override
  public String issue(ProofTokenRequest request) {
    var header =
        new JWSHeader.Builder(JWSAlgorithm.ES256).keyID(key.kid()).type(JOSEObjectType.JWT).build();
    var claims =
        new JWTClaimsSet.Builder()
            .issuer(ISSUER)
            .audience(AUDIENCE)
            .jwtID(UUID.randomUUID().toString())
            .issueTime(Date.from(request.issuedAt()))
            .expirationTime(Date.from(request.expiresAt()))
            .claim("session_id", request.sessionId().toString())
            .claim("participation_id", request.participationId().toString())
            .claim("connection_id", request.connectionId().toString())
            .build();
    var jwt = new SignedJWT(header, claims);
    try {
      jwt.sign(signer);
    } catch (JOSEException exception) {
      throw new IllegalStateException("Falha ao assinar o token da prova.", exception);
    }
    return jwt.serialize();
  }
}
