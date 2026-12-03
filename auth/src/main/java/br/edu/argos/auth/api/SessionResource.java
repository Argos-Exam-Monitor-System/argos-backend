package br.edu.argos.auth.api;

/**
 * Recursos cujo acesso depende do dono da sessão (SPEC-007, seção 7.6). Cada tipo é resolvido pelo
 * módulo dono, na tarefa indicada.
 */
public enum SessionResource {
  /** T13. */
  SESSION,
  /** T14. */
  PARTICIPATION,
  /** T21. */
  EVENT,
  /** T27. */
  REPORT,
  /** T23. */
  EVIDENCE
}
