package br.edu.argos.evidence.messaging;

import br.edu.argos.evidence.usecases.ReconcileEvidence;
import br.edu.argos.monitoring.api.PrintRegistrado;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

@Component
class PrintListener {

  static final String ID = "evidence.print-registered";
  private final ReconcileEvidence evidence;

  PrintListener(ReconcileEvidence evidence) {
    this.evidence = evidence;
  }

  @ApplicationModuleListener(id = ID)
  void on(PrintRegistrado print) {
    evidence.onPrint(print);
  }
}
