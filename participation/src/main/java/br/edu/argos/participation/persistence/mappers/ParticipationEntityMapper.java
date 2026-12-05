package br.edu.argos.participation.persistence.mappers;

import br.edu.argos.participation.domain.Computer;
import br.edu.argos.participation.domain.Connection;
import br.edu.argos.participation.domain.ConnectionStatus;
import br.edu.argos.participation.domain.Participation;
import br.edu.argos.participation.domain.ParticipationStatus;
import br.edu.argos.participation.persistence.entities.Computador;
import br.edu.argos.participation.persistence.entities.Conexao;
import br.edu.argos.participation.persistence.entities.Participacao;
import br.edu.argos.participation.persistence.entities.TipoStatusConexao;
import br.edu.argos.participation.persistence.entities.TipoStatusParticipacao;

/** Conversão entre o domínio e as entidades de {@code participacoes}, {@code conexoes} e … */
public final class ParticipationEntityMapper {

  private ParticipationEntityMapper() {}

  public static Participation toDomain(Participacao entity) {
    return new Participation(
        entity.getId(),
        entity.getSessaoId(),
        entity.getParticipanteId(),
        status(entity.getStatusParticipacao()),
        entity.getAvisoAceitoEm(),
        entity.isIngressoTardio(),
        entity.getVerificadoPorId(),
        entity.getVerificadoEm(),
        entity.getCriadoEm(),
        entity.getEncerradoEm());
  }

  /** Copia o estado mutável; id, sessão, participante e criação não mudam. */
  public static void apply(Participation participation, Participacao entity) {
    entity.setStatusParticipacao(status(participation.status()));
    entity.setAvisoAceitoEm(participation.noticeAcceptedAt());
    entity.setIngressoTardio(participation.lateEntry());
    entity.setVerificadoPorId(participation.verifiedBy());
    entity.setVerificadoEm(participation.verifiedAt());
    entity.setEncerradoEm(participation.endedAt());
  }

  public static Connection toDomain(Conexao entity) {
    return new Connection(
        entity.getId(),
        entity.getParticipacaoId(),
        entity.getComputadorId(),
        entity.getSistemaOperacional(),
        entity.getContaSo(),
        entity.isContaSoDivergente(),
        entity.getSituacaoInicial(),
        status(entity.getStatusConexao()),
        entity.getTrocaAutorizadaPorId(),
        entity.getIngressadoEm(),
        entity.getVistoPorUltimoEm(),
        entity.getUltimoNumeroSequencia(),
        entity.getEncerradoEm());
  }

  public static Conexao apply(Connection connection, Conexao entity) {
    entity.setSistemaOperacional(connection.os());
    entity.setContaSo(connection.windowsUser());
    entity.setContaSoDivergente(connection.windowsUserMismatch());
    entity.setSituacaoInicial(connection.initialState());
    entity.setStatusConexao(status(connection.status()));
    entity.setTrocaAutorizadaPorId(connection.swapAuthorizedBy());
    entity.setVistoPorUltimoEm(connection.lastSeenAt());
    entity.setUltimoNumeroSequencia(connection.lastSequence());
    entity.setEncerradoEm(connection.endedAt());
    return entity;
  }

  public static Computer toDomain(Computador entity) {
    return new Computer(
        entity.getId(), entity.getIdentificadorHash(), entity.getNomeHost(), entity.getCriadoEm());
  }

  public static TipoStatusParticipacao status(ParticipationStatus status) {
    return switch (status) {
      case PENDING -> TipoStatusParticipacao.pendente;
      case APPROVED -> TipoStatusParticipacao.confirmado;
      case REJECTED -> TipoStatusParticipacao.rejeitado;
      case ENDED -> TipoStatusParticipacao.encerrado;
    };
  }

  static ParticipationStatus status(TipoStatusParticipacao status) {
    return switch (status) {
      case pendente -> ParticipationStatus.PENDING;
      case confirmado -> ParticipationStatus.APPROVED;
      case rejeitado -> ParticipationStatus.REJECTED;
      case encerrado -> ParticipationStatus.ENDED;
    };
  }

  static TipoStatusConexao status(ConnectionStatus status) {
    return switch (status) {
      case ONLINE -> TipoStatusConexao.online;
      case OFFLINE -> TipoStatusConexao.offline;
      case CLOSED -> TipoStatusConexao.encerrada;
    };
  }

  static ConnectionStatus status(TipoStatusConexao status) {
    return switch (status) {
      case online -> ConnectionStatus.ONLINE;
      case offline -> ConnectionStatus.OFFLINE;
      case encerrada -> ConnectionStatus.CLOSED;
    };
  }
}
