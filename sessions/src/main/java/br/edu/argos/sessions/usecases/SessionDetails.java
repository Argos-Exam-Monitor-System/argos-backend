package br.edu.argos.sessions.usecases;

import br.edu.argos.auth.api.UserSummary;
import br.edu.argos.sessions.domain.Session;

/** Sessão com o professor responsável, para a resposta. */
public record SessionDetails(Session session, UserSummary teacher) {}
