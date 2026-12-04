package br.edu.argos.sessions.config;

import br.edu.argos.sessions.usecases.CloseExpiredSessionsUseCase;
import br.edu.argos.sessions.usecases.SessionClock;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Verifica o horário-limite das sessões a cada {@code argos.sessions.deadline-check-interval}
 * (padrão de 10 s; SPEC-011, seção 7.5).
 */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
class SessionDeadlineScheduler {

  private final CloseExpiredSessionsUseCase closeExpired;

  SessionDeadlineScheduler(CloseExpiredSessionsUseCase closeExpired) {
    this.closeExpired = closeExpired;
  }

  @Scheduled(fixedDelayString = "${argos.sessions.deadline-check-interval:PT10S}")
  void closeExpiredSessions() {
    closeExpired.execute(SessionClock.now());
  }
}
