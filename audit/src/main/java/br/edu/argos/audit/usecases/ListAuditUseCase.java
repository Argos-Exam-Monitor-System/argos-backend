package br.edu.argos.audit.usecases;

import br.edu.argos.audit.persistence.AuditRepository;
import br.edu.argos.audit.persistence.entities.Auditoria;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Consulta paginada, sem modificar o histórico. A autorização está na matriz HTTP. */
@Service
public class ListAuditUseCase {
  private final AuditRepository store;

  ListAuditUseCase(AuditRepository store) {
    this.store = store;
  }

  @Transactional(readOnly = true)
  public Page<Auditoria> execute(AuditFilter filter, int page, int size) {
    return store.find(filter, page, size);
  }
}
