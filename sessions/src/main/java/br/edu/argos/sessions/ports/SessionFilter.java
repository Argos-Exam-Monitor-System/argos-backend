package br.edu.argos.sessions.ports;

import br.edu.argos.sessions.domain.SessionStatus;
import java.time.Instant;
import java.util.UUID;

/**
 * Filtros da visão institucional (SPEC-023, seção 7.2). Cada campo nulo não filtra; os presentes se
 * somam (Q-05).
 *
 * @param teacherId professor responsável (Q-01)
 * @param teacherName trecho do nome do professor responsável
 * @param classGroup turma, comparada sem diferenciar maiúsculas e sem os espaços das pontas (Q-02)
 * @param createdFrom início do período pela data de criação, inclusivo (P-02, Q-03)
 * @param createdTo fim do período pela data de criação, exclusivo (P-02, Q-03)
 * @param status estado da sessão
 */
public record SessionFilter(
    UUID teacherId,
    String teacherName,
    String classGroup,
    Instant createdFrom,
    Instant createdTo,
    SessionStatus status) {

  public SessionFilter {
    teacherName = teacherName == null || teacherName.isBlank() ? null : teacherName.strip();
    classGroup = classGroup == null || classGroup.isBlank() ? null : classGroup.strip();
  }
}
