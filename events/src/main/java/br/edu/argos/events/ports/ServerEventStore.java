package br.edu.argos.events.ports;

import br.edu.argos.events.domain.ServerEvent;

/** Gravação dos eventos gerados pela API na tabela de eventos (PT-PD-01). */
public interface ServerEventStore {

  void save(ServerEvent event);
}
