-- ARGOS DER rev. 3 (01/12/2026). Flyway owns the schema.

CREATE TYPE status_sessao_avaliacao AS ENUM ('criada', 'em_andamento', 'finalizada');
CREATE TYPE tipo_encerramento_sessao AS ENUM ('professor', 'horario_limite');
CREATE TYPE tipo_status_participacao AS ENUM ('pendente', 'confirmado', 'rejeitado', 'encerrado');
CREATE TYPE tipo_status_conexao AS ENUM ('online', 'offline', 'encerrada');
CREATE TYPE tipo_classificacao_evento AS ENUM ('registro', 'alerta');
CREATE TYPE tipo_origem_evento AS ENUM ('cliente', 'servidor');
CREATE TYPE status_evidencia AS ENUM ('pendente', 'recebida', 'recebida_com_atraso', 'inconsistente', 'nao_recebida');
CREATE TYPE status_geracao_relatorio AS ENUM ('pendente', 'processando', 'pronto', 'falhou');
CREATE TYPE tipo_relatorio AS ENUM ('geral', 'individual');
CREATE TYPE tipo_autor_preset AS ENUM ('sistema', 'professor');
CREATE TYPE categoria_item_blacklist AS ENUM ('programa', 'site', 'extensao', 'sinal_geral');
CREATE TYPE tipo_item_livre AS ENUM ('programa', 'dominio_url');

CREATE TABLE usuarios (
    id UUID NOT NULL,
    identity_subject VARCHAR(100) NOT NULL,
    matricula VARCHAR(30) NOT NULL,
    nome_completo VARCHAR(150) NOT NULL,
    email VARCHAR(150),
    criado_em TIMESTAMPTZ NOT NULL,
    CONSTRAINT pk_usuarios PRIMARY KEY (id),
    CONSTRAINT uq_usuarios_identity_subject UNIQUE (identity_subject),
    CONSTRAINT uq_usuarios_matricula UNIQUE (matricula),
    CONSTRAINT uq_usuarios_email UNIQUE (email)
);

CREATE TABLE computadores (
    id UUID NOT NULL,
    identificador_hash VARCHAR(100) NOT NULL,
    nome_host VARCHAR(100) NOT NULL,
    criado_em TIMESTAMPTZ NOT NULL,
    CONSTRAINT pk_computadores PRIMARY KEY (id),
    CONSTRAINT uq_computadores_identificador_hash UNIQUE (identificador_hash)
);

CREATE TABLE catalogo_itens_blacklist (
    id UUID NOT NULL,
    nome VARCHAR(150) NOT NULL,
    categoria categoria_item_blacklist NOT NULL,
    regras JSON NOT NULL,
    ativo BOOLEAN NOT NULL,
    criado_em TIMESTAMPTZ NOT NULL,
    CONSTRAINT pk_catalogo_itens_blacklist PRIMARY KEY (id)
);

CREATE TABLE presets_blacklist (
    id UUID NOT NULL,
    nome VARCHAR(150) NOT NULL,
    autor_tipo tipo_autor_preset NOT NULL,
    autor_id UUID,
    origem_preset_id UUID,
    criado_em TIMESTAMPTZ NOT NULL,
    atualizado_em TIMESTAMPTZ,
    excluido_em TIMESTAMPTZ,
    CONSTRAINT pk_presets_blacklist PRIMARY KEY (id),
    CONSTRAINT fk_presets_blacklist_autor_id FOREIGN KEY (autor_id) REFERENCES usuarios (id),
    CONSTRAINT fk_presets_blacklist_origem_preset_id FOREIGN KEY (origem_preset_id) REFERENCES presets_blacklist (id)
);

CREATE TABLE itens_preset (
    id UUID NOT NULL,
    preset_id UUID NOT NULL,
    catalogo_item_id UUID,
    tipo_item_livre tipo_item_livre,
    valor_livre VARCHAR(255),
    CONSTRAINT pk_itens_preset PRIMARY KEY (id),
    CONSTRAINT fk_itens_preset_preset_id FOREIGN KEY (preset_id) REFERENCES presets_blacklist (id),
    CONSTRAINT fk_itens_preset_catalogo_item_id FOREIGN KEY (catalogo_item_id) REFERENCES catalogo_itens_blacklist (id),
    CONSTRAINT ck_itens_preset_origem CHECK (
        (catalogo_item_id IS NOT NULL AND tipo_item_livre IS NULL AND valor_livre IS NULL)
        OR (catalogo_item_id IS NULL AND tipo_item_livre IS NOT NULL AND valor_livre IS NOT NULL)
    )
);

CREATE TABLE sessoes_avaliacao (
    id UUID NOT NULL,
    professor_id UUID NOT NULL,
    preset_id UUID NOT NULL,
    titulo_avaliacao VARCHAR(200) NOT NULL,
    turma VARCHAR(100) NOT NULL,
    descricao TEXT,
    status status_sessao_avaliacao NOT NULL,
    horario_limite TIMESTAMPTZ NOT NULL,
    tipo_encerramento tipo_encerramento_sessao,
    codigo_acesso_hash VARCHAR(255) NOT NULL,
    codigo_acesso_gerado_em TIMESTAMPTZ NOT NULL,
    blacklist_versao_atual INTEGER NOT NULL,
    criado_em TIMESTAMPTZ NOT NULL,
    iniciado_em TIMESTAMPTZ,
    finalizado_em TIMESTAMPTZ,
    CONSTRAINT pk_sessoes_avaliacao PRIMARY KEY (id),
    CONSTRAINT fk_sessoes_avaliacao_professor_id FOREIGN KEY (professor_id) REFERENCES usuarios (id),
    CONSTRAINT fk_sessoes_avaliacao_preset_id FOREIGN KEY (preset_id) REFERENCES presets_blacklist (id)
);

-- PD-18: applies to the stored representation of the code.
CREATE UNIQUE INDEX uq_sessoes_avaliacao_codigo_nao_finalizada
    ON sessoes_avaliacao (codigo_acesso_hash)
    WHERE status <> 'finalizada';

CREATE TABLE versoes_blacklist_sessao (
    id UUID NOT NULL,
    sessao_id UUID NOT NULL,
    versao INTEGER NOT NULL,
    conteudo JSON NOT NULL,
    assinatura VARCHAR(512) NOT NULL,
    criado_em TIMESTAMPTZ NOT NULL,
    CONSTRAINT pk_versoes_blacklist_sessao PRIMARY KEY (id),
    CONSTRAINT fk_versoes_blacklist_sessao_sessao_id FOREIGN KEY (sessao_id) REFERENCES sessoes_avaliacao (id),
    CONSTRAINT uq_versoes_blacklist_sessao_versao UNIQUE (sessao_id, versao)
);

CREATE TABLE participacoes (
    id UUID NOT NULL,
    sessao_id UUID NOT NULL,
    participante_id UUID NOT NULL,
    status_participacao tipo_status_participacao NOT NULL,
    aviso_aceito_em TIMESTAMPTZ NOT NULL,
    ingresso_tardio BOOLEAN NOT NULL,
    verificado_por_id UUID,
    verificado_em TIMESTAMPTZ,
    criado_em TIMESTAMPTZ NOT NULL,
    encerrado_em TIMESTAMPTZ,
    CONSTRAINT pk_participacoes PRIMARY KEY (id),
    CONSTRAINT fk_participacoes_sessao_id FOREIGN KEY (sessao_id) REFERENCES sessoes_avaliacao (id),
    CONSTRAINT fk_participacoes_participante_id FOREIGN KEY (participante_id) REFERENCES usuarios (id),
    CONSTRAINT fk_participacoes_verificado_por_id FOREIGN KEY (verificado_por_id) REFERENCES usuarios (id),
    CONSTRAINT uq_participacoes_sessao_participante UNIQUE (sessao_id, participante_id)
);

CREATE TABLE conexoes (
    id UUID NOT NULL,
    participacao_id UUID NOT NULL,
    computador_id UUID NOT NULL,
    sistema_operacional VARCHAR(50) NOT NULL,
    conta_so VARCHAR(100) NOT NULL,
    conta_so_divergente BOOLEAN NOT NULL,
    situacao_inicial JSON,
    status_conexao tipo_status_conexao NOT NULL,
    troca_autorizada_por_id UUID,
    ingressado_em TIMESTAMPTZ NOT NULL,
    visto_por_ultimo_em TIMESTAMPTZ,
    ultimo_numero_sequencia BIGINT NOT NULL,
    encerrado_em TIMESTAMPTZ,
    CONSTRAINT pk_conexoes PRIMARY KEY (id),
    CONSTRAINT fk_conexoes_participacao_id FOREIGN KEY (participacao_id) REFERENCES participacoes (id),
    CONSTRAINT fk_conexoes_computador_id FOREIGN KEY (computador_id) REFERENCES computadores (id),
    CONSTRAINT fk_conexoes_troca_autorizada_por_id FOREIGN KEY (troca_autorizada_por_id) REFERENCES usuarios (id)
);

CREATE TABLE eventos (
    id UUID NOT NULL,
    conexao_id UUID NOT NULL,
    numero_sequencia BIGINT,
    origem tipo_origem_evento NOT NULL,
    tipo_evento VARCHAR(80) NOT NULL,
    classificacao tipo_classificacao_evento NOT NULL,
    item_blacklist VARCHAR(150),
    blacklist_versao INTEGER,
    dados_evento JSON NOT NULL,
    ocorrido_em TIMESTAMPTZ NOT NULL,
    recebido_em TIMESTAMPTZ NOT NULL,
    assinatura CHAR(64),
    divergencia_classificacao BOOLEAN NOT NULL,
    analisado_em TIMESTAMPTZ,
    analisado_por_id UUID,
    CONSTRAINT pk_eventos PRIMARY KEY (id),
    CONSTRAINT fk_eventos_conexao_id FOREIGN KEY (conexao_id) REFERENCES conexoes (id),
    CONSTRAINT fk_eventos_analisado_por_id FOREIGN KEY (analisado_por_id) REFERENCES usuarios (id),
    CONSTRAINT uq_eventos_conexao_sequencia UNIQUE (conexao_id, numero_sequencia),
    CONSTRAINT ck_eventos_campos_por_origem CHECK (
        (origem = 'cliente' AND numero_sequencia IS NOT NULL AND assinatura IS NOT NULL)
        OR (origem = 'servidor' AND numero_sequencia IS NULL AND assinatura IS NULL)
    )
);

CREATE TABLE evidencias (
    id UUID NOT NULL,
    evento_id UUID NOT NULL,
    sha256 CHAR(64) NOT NULL,
    storage_key VARCHAR(500) NOT NULL,
    status_evidencia status_evidencia NOT NULL,
    tamanho_bytes INTEGER,
    recebida_em TIMESTAMPTZ,
    criado_em TIMESTAMPTZ NOT NULL,
    CONSTRAINT pk_evidencias PRIMARY KEY (id),
    CONSTRAINT uq_evidencias_evento_id UNIQUE (evento_id),
    CONSTRAINT fk_evidencias_evento_id FOREIGN KEY (evento_id) REFERENCES eventos (id)
);

CREATE TABLE relatorios (
    id UUID NOT NULL,
    sessao_id UUID NOT NULL,
    participacao_id UUID,
    tipo_relatorio tipo_relatorio NOT NULL,
    solicitado_por_id UUID NOT NULL,
    status_geracao status_geracao_relatorio NOT NULL,
    solicitado_em TIMESTAMPTZ NOT NULL,
    processamento_iniciado_em TIMESTAMPTZ,
    gerado_em TIMESTAMPTZ,
    storage_key VARCHAR(500),
    sha256 CHAR(64),
    paginas INTEGER,
    mensagem_erro VARCHAR(500),
    CONSTRAINT pk_relatorios PRIMARY KEY (id),
    CONSTRAINT fk_relatorios_sessao_id FOREIGN KEY (sessao_id) REFERENCES sessoes_avaliacao (id),
    CONSTRAINT fk_relatorios_participacao_id FOREIGN KEY (participacao_id) REFERENCES participacoes (id),
    CONSTRAINT fk_relatorios_solicitado_por_id FOREIGN KEY (solicitado_por_id) REFERENCES usuarios (id),
    CONSTRAINT ck_relatorios_individual_participacao CHECK (
        tipo_relatorio <> 'individual' OR participacao_id IS NOT NULL
    )
);

CREATE TABLE auditoria (
    id UUID NOT NULL,
    usuario_id UUID,
    sessao_id UUID,
    acao VARCHAR(80) NOT NULL,
    entidade VARCHAR(80) NOT NULL,
    entidade_id UUID,
    detalhes JSON,
    ocorrido_em TIMESTAMPTZ NOT NULL,
    CONSTRAINT pk_auditoria PRIMARY KEY (id),
    CONSTRAINT fk_auditoria_usuario_id FOREIGN KEY (usuario_id) REFERENCES usuarios (id),
    CONSTRAINT fk_auditoria_sessao_id FOREIGN KEY (sessao_id) REFERENCES sessoes_avaliacao (id)
);

-- Spring Modulith 2.1.2 JPA: JpaEventPublication / DefaultJpaEventPublication (UPDATE mode).
CREATE TABLE event_publication (
    id UUID PRIMARY KEY,
    publication_date TIMESTAMPTZ NOT NULL,
    listener_id VARCHAR(255) NOT NULL,
    serialized_event TEXT NOT NULL,
    event_type VARCHAR(255) NOT NULL,
    completion_date TIMESTAMPTZ,
    last_resubmission_date TIMESTAMPTZ,
    completion_attempts INTEGER NOT NULL,
    status VARCHAR(255)
);
