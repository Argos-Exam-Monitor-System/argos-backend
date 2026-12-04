package br.edu.argos.sessions.http.mappers;

import br.edu.argos.sessions.api.SessionClosure;
import br.edu.argos.sessions.domain.SessionDraft;
import br.edu.argos.sessions.domain.SessionStatus;
import br.edu.argos.sessions.http.dto.SessionDtos.AccessCode;
import br.edu.argos.sessions.http.dto.SessionDtos.Session;
import br.edu.argos.sessions.http.dto.SessionDtos.SessionCreateRequest;
import br.edu.argos.sessions.http.dto.SessionDtos.SessionCreated;
import br.edu.argos.sessions.http.dto.SharedSchemas;
import br.edu.argos.sessions.http.dto.SharedSchemas.ClosureType;
import br.edu.argos.sessions.http.dto.SharedSchemas.Page;
import br.edu.argos.sessions.http.dto.SharedSchemas.UserRef;
import br.edu.argos.sessions.usecases.CreatedSession;
import br.edu.argos.sessions.usecases.IssuedCode;
import br.edu.argos.sessions.usecases.ListSessionsUseCase;
import br.edu.argos.sessions.usecases.SessionDetails;

/** Conversão entre os DTOs do contrato e o domínio da sessão. */
public final class SessionHttpMapper {

  private SessionHttpMapper() {}

  /** Título, turma e descrição gravados sem os espaços das pontas; descrição vazia vira nula. */
  public static SessionDraft toDraft(SessionCreateRequest request) {
    var description = request.description() == null ? null : request.description().strip();
    return new SessionDraft(
        request.title().strip(),
        request.classGroup().strip(),
        description == null || description.isEmpty() ? null : description,
        request.deadline(),
        request.presetId());
  }

  public static SessionStatus toStatus(SharedSchemas.SessionStatus status) {
    if (status == null) {
      return null;
    }
    return switch (status) {
      case created -> SessionStatus.CREATED;
      case in_progress -> SessionStatus.IN_PROGRESS;
      case finished -> SessionStatus.FINISHED;
    };
  }

  public static Session toResponse(SessionDetails details) {
    var session = details.session();
    return new Session(
        session.id(),
        session.title(),
        session.classGroup(),
        session.description(),
        session.deadline(),
        session.presetId(),
        status(session.status()),
        session.closure() == null ? null : closure(session.closure()),
        session.blacklistVersion(),
        new UserRef(details.teacher().id(), details.teacher().name()),
        session.createdAt(),
        session.codeGeneratedAt(),
        session.startedAt(),
        session.endedAt());
  }

  public static SessionCreated toCreated(CreatedSession created) {
    var session = created.details().session();
    var teacher = created.details().teacher();
    return new SessionCreated(
        session.id(),
        session.title(),
        session.classGroup(),
        session.description(),
        session.deadline(),
        session.presetId(),
        status(session.status()),
        session.blacklistVersion(),
        new UserRef(teacher.id(), teacher.name()),
        session.createdAt(),
        session.codeGeneratedAt(),
        created.code());
  }

  public static AccessCode toAccessCode(IssuedCode code) {
    return new AccessCode(code.code(), code.generatedAt());
  }

  public static Page<Session> toPage(ListSessionsUseCase.Result result) {
    return new Page<>(
        result.items().stream().map(SessionHttpMapper::toResponse).toList(),
        result.page(),
        result.size(),
        result.totalItems(),
        result.totalPages());
  }

  private static SharedSchemas.SessionStatus status(SessionStatus status) {
    return switch (status) {
      case CREATED -> SharedSchemas.SessionStatus.created;
      case IN_PROGRESS -> SharedSchemas.SessionStatus.in_progress;
      case FINISHED -> SharedSchemas.SessionStatus.finished;
    };
  }

  private static ClosureType closure(SessionClosure closure) {
    return switch (closure) {
      case TEACHER -> ClosureType.teacher;
      case DEADLINE -> ClosureType.deadline;
    };
  }
}
