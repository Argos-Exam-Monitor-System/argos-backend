package br.edu.argos.sessions.usecases;

import br.edu.argos.sessions.domain.AccessCode;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Novo código de ingresso; o anterior deixa de valer na hora (RF-12; CT-015). */
@Service
public class RegenerateCodeUseCase {

  private final SessionTransitions transitions;
  private final AccessCodeIssuer codes;

  RegenerateCodeUseCase(SessionTransitions transitions, AccessCodeIssuer codes) {
    this.transitions = transitions;
    this.codes = codes;
  }

  @Transactional
  public IssuedCode execute(UUID id) {
    var now = SessionClock.now();
    var code = codes.issue();
    transitions.apply(id, current -> current.withNewCode(AccessCode.hash(code), now));
    return new IssuedCode(code, now);
  }
}
