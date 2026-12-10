# T52 — Testar a auditoria no Insomnia, começando pelo login

Este roteiro usa a configuração local do ARGOS e o Insomnia **12.5.0**, encontrado na
máquina durante a preparação. Não pressupõe que você já saiba obter um token.
A coleção contém 24 requisições, com login configurado e scripts para preencher ids/datas.

Arquivo para importar: [027-auditoria-insomnia.json](027-auditoria-insomnia.json).

Para conferir somente criação e finalização de sessão, siga o [roteiro da
SPEC-027](../specs/027-modulo-auditoria.md#homologação-local). O roteiro abaixo também
exercita a trilha de participação e a proteção do histórico.

**Status:** roteiro e coleção preparados; execução manual no Insomnia **A EXECUTAR**.
Os testes automatizados do backend não equivalem à execução deste roteiro.
A coleção foi validada como JSON v4, suas referências internas foram conferidas e os dez
scripts passaram na verificação de sintaxe JavaScript. Uma chamada sem login ao endpoint
de autorização local retornou 200 e o formulário do Keycloak, confirmando que o client,
o redirect_uri e o desafio PKCE do roteiro foram aceitos. Nenhum login foi feito pelo agente.


## 1. Conferir se os serviços estão ligados

Na preparação deste guia, o Keycloak estava rodando em `http://localhost:8081` e a API
respondia `200` em `http://localhost:8080/actuator/health`.

A primeira requisição da pasta `01 — Produzir as ações` verifica a API:

- Método: `GET`.
- URL: `http://localhost:8080/actuator/health`.
- Auth: `No Auth`/`None`.
- Clique em **Send**.
- Esperado: `200 OK` e `{"status":"UP"}`.

Se a API já responder, prossiga; não é necessário iniciar outro processo nem a dashboard.
Se não responder, consulte os comandos de inicialização ao final deste guia.

## 2. Importar a coleção pronta

1. Abra o Insomnia.
2. Use **Import** e a opção **File** para importar um arquivo.
3. Selecione, dentro do seu projeto:

   ```text
   argos-backend/docs/testing/027-auditoria-insomnia.json
   ```

4. Confirme a importação da coleção **ARGOS — T52 auditoria**.
5. Ela deve mostrar três pastas:
   - `00 — Obter os três tokens`;
   - `01 — Produzir as ações (seguir a ordem)`;
   - `02 — Consultar e testar permissões`.

Nenhum token ou senha vem preenchido no arquivo. Eles serão obtidos na sua máquina.
Não é necessário configurar autenticação requisição por requisição: a coleção já indica
qual das três variáveis de token cada chamada utiliza.

### Se a Base Environment aparecer vazia após importar

No canto superior direito de **Manage Environments**, desligue **Table View** para abrir
o editor JSON. Se os campos não aparecerem, substitua o conteúdo por este JSON e clique
em **Close** (ou salve se a sua versão solicitar). Não é necessário reimportar as URLs.

```json
{
  "base_url": "http://localhost:8080",
  "professor_token": "",
  "participante_token": "",
  "coordenador_token": "",
  "preset_id": "",
  "session_id": "",
  "session_code": "",
  "participation_id": "",
  "connection_id": "",
  "professor_id": "",
  "audit_id": "",
  "deadline": "",
  "notice_accepted_at": "",
  "created_at": "",
  "query_to": "",
  "audit_original": ""
}
```

Depois preencha os três campos de token conforme o login descrito abaixo. Os demais ids e
datas serão preenchidos pelos scripts. A coleção foi corrigida para declarar explicitamente
`environmentType: json`, evitando que os dados JSON sejam inicialmente mostrados como uma
tabela vazia no Insomnia 12.5. A correção foi conferida no arquivo; a UI não foi reimportada
pelo agente.

## 3. Saber qual usuário e senha usar

Estas contas já estão definidas no realm local `argos-dev`:

| Token a obter | Usuário de login | Papel | Onde guardar depois |
| --- | --- | --- | --- |
| Professor | `professor-a` | professor | `professor_token` |
| Participante | `participante-1` | participante | `participante_token` |
| Coordenador | `coordenador` | coordenador e professor | `coordenador_token` |

A senha das contas locais é o valor que você configurou em **ARGOS_DEV_PASSWORD** no
arquivo `argos-infra/.env`. Abra esse arquivo no seu editor e procure essa variável.
O exemplo documentado no README da infra é `ArgosDev-2026`; só use esse valor se foi
realmente o utilizado na importação do seu realm.

Essas são contas fictícias locais. A senha do administrador do Keycloak é outra:
`KEYCLOAK_ADMIN_PASSWORD`. Não use a senha do administrador no login de professor/aluno.

Se você alterou `ARGOS_DEV_PASSWORD` depois de o realm ter sido importado, isso não muda
a senha das contas existentes. Nesse caso, consulte “Senha recusada” ao final.

## 4. Obter o token do professor

1. Abra a pasta **00 — Obter os três tokens**.
2. Abra **01 — Token de professor-a (Auth → Fetch Tokens)**.
3. Clique na aba **Auth** da requisição. O tipo já deve ser **OAuth 2.0**.
4. Confira estes valores, que já vêm preenchidos:

   | Campo no Insomnia | Valor |
   | --- | --- |
   | Grant Type | `Authorization Code` |
   | Authorization URL | `http://localhost:8081/realms/argos-dev/protocol/openid-connect/auth?prompt=login&login_hint=professor-a` |
   | Access Token URL | `http://localhost:8081/realms/argos-dev/protocol/openid-connect/token` |
   | Client ID | `argos-dashboard` |
   | Client Secret | vazio |
   | Redirect URL | `http://localhost:5173/sessoes` |
   | Scope | `openid profile` |
   | Use PKCE | ligado |
   | Code Challenge Method | `SHA-256` |
   | Credentials | `In Request Body` |
   | Use Default Browser | **desligado** |

5. Clique em **Fetch Tokens**. Essa etapa é diferente de **Send**.
6. Uma janela de login do Keycloak deve abrir **dentro do Insomnia**.
7. Entre com `professor-a` e a senha de `ARGOS_DEV_PASSWORD`.
8. Após o login, a janela fecha e o Insomnia apresenta o **Access Token**.
9. Copie o conteúdo de **Access Token**. Copie apenas o token, que normalmente começa com
   `eyJ`. Não copie `Bearer `, nem ID Token, nem Refresh Token.

O retorno `/sessoes` já é permitido para `argos-dashboard`. A janela interna do Insomnia
captura o código de autorização nesse retorno; a dashboard não precisa estar rodando.
Com **Use Default Browser ligado**, a versão instalada muda o endereço de retorno para
um endereço do Insomnia que não está cadastrado nesse client. Por isso, mantenha-o desligado.
Não é preciso alterar o realm nem habilitar login por senha direto.

## 5. Guardar o token para as chamadas da coleção

1. Na coleção, abra o menu de ambiente — normalmente identificado como **Base Environment** —
   e escolha **Manage Environments**/**Edit**. No Insomnia 12.5 também é possível abrir o
   editor de ambientes por **Ctrl+E**.
2. No JSON do ambiente, localize:

   ```json
   "professor_token": ""
   ```

3. Cole o token **entre as aspas**:

   ```json
   "professor_token": "cole_aqui_o_access_token_do_professor"
   ```

   O texto acima é ilustrativo: substitua-o pelo token que acabou de copiar.
4. Mantenha as outras variáveis e feche/salve o editor.

Não acrescente a palavra `Bearer`: as requisições já têm esse prefixo configurado.
Não cole tokens neste guia ou no arquivo JSON versionado do projeto.

## 6. Obter os outros dois tokens

Repita as etapas 4–5 com as outras requisições da pasta de login:

| Requisição | Entrar como | Colar no campo do ambiente |
| --- | --- | --- |
| `02 — Token de participante-1` | `participante-1` | `participante_token` |
| `03 — Token de coordenador` | `coordenador` | `coordenador_token` |

As URLs de autorização já têm o nome correspondente e pedem login novamente, para evitar
reutilizar a sessão do usuário anterior. Confira o nome antes de confirmar cada login.
Os demais campos OAuth são os mesmos da tabela do professor.

Ao terminar, você deve ter três tokens diferentes nas três variáveis. Os campos de ids
podem continuar vazios: os scripts vão preenchê-los a partir das respostas reais.
Se o token expirar durante o teste, repita **Fetch Tokens** para aquela conta e substitua
somente a variável correspondente.

## 7. Criar os registros de auditoria

Abra a pasta **01 — Produzir as ações** e envie as requisições exatamente nesta ordem.
Os corpos JSON e a autenticação já estão configurados. Basta abrir cada uma e clicar **Send**.

| Etapa/nome | Método e caminho | Quem faz | Resultado esperado |
| --- | --- | --- | --- |
| 00 — Conferir API | `GET /actuator/health` | sem token | 200; status UP |
| 01 — Buscar preset | `GET /api/v1/presets` | professor | 200; script salva o primeiro preset disponível |
| 02 — Criar sessão | `POST /api/v1/sessions` | professor | 201; script salva session_id, código, professor_id e created_at |
| 03 — Participante pede ingresso | `POST /api/v1/enrollments` | participante-1 | 201; participação pending; script salva participation_id/connection_id |
| 04 — Professor recusa ingresso | `POST /api/v1/participations/{participation_id}/reject` | professor | 200; participação rejected |
| 05 — Participante pede novamente | `POST /api/v1/enrollments` | participante-1 | 201; mesmo participation_id e nova connection_id |
| 06 — Professor aprova | `POST /api/v1/participations/{participation_id}/approve` | professor | 200; participação approved |
| 07 — Participante sai | `POST /api/v1/participations/{participation_id}/leave` | participante-1 | 200; participação ended |
| 08 — Professor encerra sessão | `POST /api/v1/sessions/{session_id}/end` | professor | 200; sessão finished |

A sessão recebe prazo de duas horas a partir do envio; o horário do aviso de ingresso é
calculado antes de cada pedido. Você não precisa inventar datas, códigos ou UUIDs.
A conta `participante-1` usa matrícula sintética `90000004`, já preenchida como usuário do Windows.

**Envie cada ação uma vez**, exceto o novo pedido previsto na etapa 05. Repetir uma ação já
concluída pode retornar 409 ou acrescentar outro pedido legítimo. Para começar de novo,
execute novamente as etapas 01 e 02 e siga a sequência inteira na sessão nova.

## 8. Consultar a auditoria e testar as permissões

Abra a pasta **02 — Consultar e testar permissões** e siga a ordem:

| Etapa/nome | Resultado esperado |
| --- | --- |
| 09 — Coordenador consulta trilha | 200 e `total_items: 7`; salva audit_id e uma fotografia da resposta |
| 10 — Filtrar aprovação e autor | 200; exatamente um registro de `participation.approved`, com o professor como autor |
| 11 — Filtrar período | 200 com os sete registros da sessão dentro do período calculado |
| 12 — Paginar | 200 com um item em items, total_items 7 e total_pages 7 |
| 13 — Professor não consulta auditoria | 403 |
| 14 — Participante não consulta auditoria | 403 |
| 15 — Sem token | 401 |
| 16 — Tamanho inválido (size=201) | 400, com errors no ProblemDetail |
| 17 — Coordenador tenta alterar | 403 |
| 18 — Coordenador tenta excluir | 403 |
| 19 — Coordenador tenta inserir | 403 |
| 20 — Consultar novamente e comparar | 200; script de comparação passa, preservando o conteúdo original |

A etapa 09 chama:

```text
http://localhost:8080/api/v1/audit?session_id={{ _.session_id }}
```

O Insomnia substitui a variável pelo id real salvo na etapa 02.
Na resposta, devem existir estas ações:

- `session.created`: uma vez, com o título da sessão e a identidade do professor;
- `participation.requested`: duas vezes;
- `participation.rejected`: uma vez;
- `participation.approved`: uma vez;
- `participation.left`: uma vez;
- `session.ended`: uma vez.

A gravação é assíncrona. Se a etapa 09 ainda mostrar menos de sete registros, envie
**apenas essa consulta** novamente. A fotografia original e audit_id são salvos quando
os sete registros aparecerem. Crie a sessão deste roteiro depois de iniciar o backend
com a correção.

Nas etapas 17–19, receber 403 é o **resultado correto**. Na etapa 20, veja os resultados dos
testes do script da requisição: `Conteúdo original preservado` deve passar. A consulta também
deve continuar mostrando sete registros.

O pedido de relatório já é exercitado pela integração HTTP de `AuditIntegrationTest`.

## 9. Se aparecer um erro

| Sintoma | O que conferir/fazer |
| --- | --- |
| Connection refused / não conecta | Conferir se a API está em localhost:8080 e Keycloak em localhost:8081 |
| Invalid redirect_uri | Use Default Browser desligado; Redirect URL exatamente http://localhost:5173/sessoes; Client ID argos-dashboard |
| Invalid client / unauthorized_client | Client Secret vazio; Credentials In Request Body; Grant Type Authorization Code; Client ID argos-dashboard |
| Missing code_challenge / PKCE | Use PKCE ligado e Code Challenge Method SHA-256 |
| Login abre fora do Insomnia | Desligar Use Default Browser antes de Fetch Tokens |
| Senha recusada | Conferir senha original de importação; se necessário redefinir somente a conta local pelo procedimento abaixo |
| 401 em uma chamada que deveria funcionar | Token não preenchido/expirado, token errado ou emissor diferente; fazer login em http://localhost:8081 e copiar Access Token sem Bearer |
| 403 em buscar preset/criar sessão | Conferir se professor_token veio de professor-a |
| 403 em aprovar/recusar/encerrar | Usar o mesmo professor-a que criou a sessão, não outro professor |
| 403 no ingresso | participante_token deve vir de participante-1 |
| 403 no GET /audit do coordenador | Conferir se coordenador_token veio de coordenador |
| 400 na criação/ingresso | Ver errors na resposta; scripts devem ter preenchido deadline/notice_accepted_at e o preset deve existir |
| Variável session_id/code/preset_id vazia | A etapa anterior não retornou o status esperado ou seu script falhou; corrigir essa etapa antes de continuar |
| 409 em aprovar/sair/encerrar | A ação pode já ter sido feita ou a ordem foi alterada; criar sessão nova pela etapa 02 e reiniciar o fluxo |
| Auditoria com menos de sete linhas | Conferir o sucesso das etapas 02–08 e repetir só o GET. Pedidos extras mudam a contagem. |
| 404 em rota que deveria existir | Conferir se o processo da API usa o JAR atualizado desta branch |
| Script final pede a fotografia original | Voltar à etapa 09 e obter os sete registros antes das tentativas de alteração |

### Senha recusada nas contas locais

Se não souber mais a senha que foi importada:

1. Abra `http://localhost:8081/admin/` no navegador.
2. Entre com o administrador indicado por `KEYCLOAK_ADMIN` e `KEYCLOAK_ADMIN_PASSWORD`
   no seu `argos-infra/.env`.
3. Selecione o realm **argos-dev**, não master.
4. Abra **Users**, busque `professor-a` e abra a conta.
5. Em **Credentials**, use **Set password**/**Reset password**, escolha uma senha de teste
   local e deixe **Temporary** desligado. Salve/confirme.
6. Repita somente para `participante-1` e `coordenador` se também precisar dessas senhas.
7. Volte ao Insomnia e use as senhas que definiu.

Não é preciso remover volumes ou recriar o banco para isso. A senha é definida nas contas
locais existentes; não exige alterar os papéis nem habilitar Direct Access Grants.

### Iniciar a API se ela não estiver rodando

Na raiz de `argos-backend`, carregue as mesmas variáveis da infra e inicie o JAR atualizado:

```bash
set -a
source ../argos-infra/.env
set +a

export DB_HOST=127.0.0.1
export DB_PORT="$POSTGRES_PORT"
export DB_NAME="$POSTGRES_DB"
export DB_USERNAME="$POSTGRES_USER"
export DB_PASSWORD="$POSTGRES_PASSWORD"
export KEYCLOAK_ISSUER_URI=http://localhost:8081/realms/argos-dev

java -jar application/target/application-0.0.1-SNAPSHOT.jar --spring.profiles.active=local
```

Para gerar o JAR com as alterações locais depois de executar os testes focados, use
`./mvnw -B -pl application -am -DskipTests package`.
Se a porta 8080 estiver ocupada pela própria API antiga, encerre esse processo com Ctrl+C
no terminal correspondente antes de iniciar o novo.

## Referências

- Configuração local: `argos-infra/keycloak/realms/argos-dev.json`, README da infra e
  `application-local.yml` do backend, conferidos durante a preparação.
- Insomnia 12.5.0 instalado: importação JSON v4, campos OAuth e captura do redirect pela
  janela interna conferidos no pacote instalado. Não se declara execução do login na UI.
- [Autenticação das requisições no Insomnia](https://developer.konghq.com/insomnia/request-authentication/).
- [Scripts antes e depois das requisições](https://developer.konghq.com/insomnia/scripts/).
- [SPEC-027 e evidências automatizadas](../specs/027-modulo-auditoria.md).
