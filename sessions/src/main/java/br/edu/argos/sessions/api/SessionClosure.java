package br.edu.argos.sessions.api;

/** Quem encerrou a sessão (DER rev. 3, {@code tipo_encerramento_sessao}). */
public enum SessionClosure {
  /** O professor encerrou a sessão (RF-15). */
  TEACHER,
  /** O horário-limite foi atingido (RF-15, RN-07). */
  DEADLINE
}
