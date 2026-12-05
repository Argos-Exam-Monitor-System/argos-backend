package br.edu.argos.participation.persistence.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "participacoes")
public class Participacao {

  @Id
  @Column(name = "id", nullable = false)
  private UUID id;

  @Column(name = "sessao_id", nullable = false)
  private UUID sessaoId;

  @Column(name = "participante_id", nullable = false)
  private UUID participanteId;

  @Enumerated(EnumType.STRING)
  @JdbcTypeCode(SqlTypes.NAMED_ENUM)
  @Column(
      name = "status_participacao",
      nullable = false,
      columnDefinition = "tipo_status_participacao")
  private TipoStatusParticipacao statusParticipacao;

  @Column(name = "aviso_aceito_em", nullable = false)
  private Instant avisoAceitoEm;

  @Column(name = "ingresso_tardio", nullable = false)
  private boolean ingressoTardio;

  @Column(name = "verificado_por_id")
  private UUID verificadoPorId;

  @Column(name = "verificado_em")
  private Instant verificadoEm;

  @Column(name = "criado_em", nullable = false)
  private Instant criadoEm;

  @Column(name = "encerrado_em")
  private Instant encerradoEm;

  protected Participacao() {}

  public UUID getId() {
    return id;
  }

  public UUID getSessaoId() {
    return sessaoId;
  }

  public UUID getParticipanteId() {
    return participanteId;
  }

  public TipoStatusParticipacao getStatusParticipacao() {
    return statusParticipacao;
  }

  public void setStatusParticipacao(TipoStatusParticipacao statusParticipacao) {
    this.statusParticipacao = statusParticipacao;
  }

  public Instant getAvisoAceitoEm() {
    return avisoAceitoEm;
  }

  public void setAvisoAceitoEm(Instant avisoAceitoEm) {
    this.avisoAceitoEm = avisoAceitoEm;
  }

  public boolean isIngressoTardio() {
    return ingressoTardio;
  }

  public void setIngressoTardio(boolean ingressoTardio) {
    this.ingressoTardio = ingressoTardio;
  }

  public UUID getVerificadoPorId() {
    return verificadoPorId;
  }

  public void setVerificadoPorId(UUID verificadoPorId) {
    this.verificadoPorId = verificadoPorId;
  }

  public Instant getVerificadoEm() {
    return verificadoEm;
  }

  public void setVerificadoEm(Instant verificadoEm) {
    this.verificadoEm = verificadoEm;
  }

  public Instant getCriadoEm() {
    return criadoEm;
  }

  public Instant getEncerradoEm() {
    return encerradoEm;
  }

  public void setEncerradoEm(Instant encerradoEm) {
    this.encerradoEm = encerradoEm;
  }
}
