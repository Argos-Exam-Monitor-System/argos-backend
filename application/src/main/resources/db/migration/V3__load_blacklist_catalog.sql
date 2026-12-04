-- T12 (#10) · Catálogo inicial de itens de blacklist e presets do sistema (RF-07, RF-09; SPEC-010).
--
-- Programas, sites, extensões e os sinais gerais do RN-19, com as características de
-- reconhecimento no formato publicado em `rules` (SPEC-006, seção 7.8): process_names,
-- original_names, signers, command_line_contains, domains, urls, extension_ids e
-- window_titles. Listas vazias são omitidas. Os sinais gerais estão sempre ativos na
-- blacklist da sessão (RN-19); a maioria é detectada pelo comportamento do cliente e não
-- tem regras. Itens novos entram por nova migração; um item retirado fica com
-- `ativo = false`, porque presets antigos podem referenciá-lo.
--
-- A composição é a decidida em `0312-C1` a `0312-C7` e `0412-catalogo` do registro de
-- decisões do argos-infra (`docs/project/contratos/blacklist.md`). Ficaram fora, por
-- `0412-catalogo`, o GitHub Copilot CLI, o Mistral Le Chat, o GitHub Copilot na versão web e
-- as extensões Claude Code, Codex e Gemini Code Assist do VS Code. As versões web de
-- WhatsApp, Telegram, Discord, Slack, Messenger e Teams fazem parte do grupo de comunicação.
--
-- Os ids são fixos para que outras migrações e o cliente possam referenciá-los:
-- 1xx programas, 2xx sites, 3xx extensões, 4xx sinais gerais e 9xx presets do sistema.

INSERT INTO catalogo_itens_blacklist (id, nome, categoria, regras, ativo, criado_em) VALUES
-- Programas de IA, inclusive as ferramentas de terminal (C1; RF-26).
('ca7a1060-0000-4000-8000-000000000101', 'ChatGPT (aplicativo)', 'programa',
 '{"process_names":["ChatGPT.exe"],"window_titles":["ChatGPT"]}', TRUE, CURRENT_TIMESTAMP),
('ca7a1060-0000-4000-8000-000000000102', 'Claude (aplicativo e Claude Code)', 'programa',
 '{"process_names":["claude.exe"],"signers":["Anthropic, PBC"],"command_line_contains":["@anthropic-ai/claude-code"],"window_titles":["Claude"]}',
 TRUE, CURRENT_TIMESTAMP),
('ca7a1060-0000-4000-8000-000000000103', 'Gemini CLI', 'programa',
 '{"command_line_contains":["@google/gemini-cli"]}', TRUE, CURRENT_TIMESTAMP),
('ca7a1060-0000-4000-8000-000000000104', 'Codex CLI', 'programa',
 '{"process_names":["codex.exe"],"command_line_contains":["@openai/codex"]}', TRUE, CURRENT_TIMESTAMP),
('ca7a1060-0000-4000-8000-000000000106', 'Ollama', 'programa',
 '{"process_names":["ollama.exe","ollama app.exe"]}', TRUE, CURRENT_TIMESTAMP),
('ca7a1060-0000-4000-8000-000000000110', 'Copilot (aplicativo do Windows)', 'programa',
 '{"process_names":["Copilot.exe"],"window_titles":["Copilot"]}', TRUE, CURRENT_TIMESTAMP),
('ca7a1060-0000-4000-8000-000000000111', 'LM Studio', 'programa',
 '{"process_names":["LM Studio.exe"],"window_titles":["LM Studio"]}', TRUE, CURRENT_TIMESTAMP),
('ca7a1060-0000-4000-8000-000000000112', 'GPT4All', 'programa',
 '{"process_names":["gpt4all.exe"],"window_titles":["GPT4All"]}', TRUE, CURRENT_TIMESTAMP),
('ca7a1060-0000-4000-8000-000000000113', 'Cursor', 'programa',
 '{"process_names":["Cursor.exe"],"window_titles":["Cursor"]}', TRUE, CURRENT_TIMESTAMP),
('ca7a1060-0000-4000-8000-000000000114', 'Windsurf', 'programa',
 '{"process_names":["Windsurf.exe"],"window_titles":["Windsurf"]}', TRUE, CURRENT_TIMESTAMP),
('ca7a1060-0000-4000-8000-000000000115', 'Aider', 'programa',
 '{"process_names":["aider.exe"],"command_line_contains":["aider-chat"]}', TRUE, CURRENT_TIMESTAMP),
-- Programas de comunicação (C4; RF-26; CT-081).
('ca7a1060-0000-4000-8000-000000000107', 'WhatsApp Desktop', 'programa',
 '{"process_names":["WhatsApp.exe","WhatsApp.Root.exe"],"window_titles":["WhatsApp"]}', TRUE, CURRENT_TIMESTAMP),
('ca7a1060-0000-4000-8000-000000000108', 'Discord', 'programa',
 '{"process_names":["Discord.exe"],"signers":["Discord Inc."],"window_titles":["Discord"]}', TRUE, CURRENT_TIMESTAMP),
('ca7a1060-0000-4000-8000-000000000109', 'Telegram Desktop', 'programa',
 '{"process_names":["Telegram.exe"],"window_titles":["Telegram"]}', TRUE, CURRENT_TIMESTAMP),
('ca7a1060-0000-4000-8000-000000000116', 'Slack', 'programa',
 '{"process_names":["slack.exe"],"window_titles":["Slack"]}', TRUE, CURRENT_TIMESTAMP),
('ca7a1060-0000-4000-8000-000000000117', 'Messenger', 'programa',
 '{"process_names":["Messenger.exe"],"window_titles":["Messenger"]}', TRUE, CURRENT_TIMESTAMP),
('ca7a1060-0000-4000-8000-000000000118', 'Microsoft Teams', 'programa',
 '{"process_names":["ms-teams.exe","Teams.exe"],"window_titles":["Microsoft Teams"]}', TRUE, CURRENT_TIMESTAMP),
-- Sites de IA (C2; RF-27; CT-040).
('ca7a1060-0000-4000-8000-000000000201', 'ChatGPT', 'site',
 '{"domains":["chatgpt.com","chat.openai.com"]}', TRUE, CURRENT_TIMESTAMP),
('ca7a1060-0000-4000-8000-000000000202', 'Gemini', 'site',
 '{"domains":["gemini.google.com"]}', TRUE, CURRENT_TIMESTAMP),
('ca7a1060-0000-4000-8000-000000000203', 'Claude', 'site',
 '{"domains":["claude.ai"]}', TRUE, CURRENT_TIMESTAMP),
('ca7a1060-0000-4000-8000-000000000204', 'Microsoft Copilot', 'site',
 '{"domains":["copilot.microsoft.com"]}', TRUE, CURRENT_TIMESTAMP),
('ca7a1060-0000-4000-8000-000000000206', 'Perplexity', 'site',
 '{"domains":["perplexity.ai"]}', TRUE, CURRENT_TIMESTAMP),
('ca7a1060-0000-4000-8000-000000000207', 'DeepSeek', 'site',
 '{"domains":["chat.deepseek.com"]}', TRUE, CURRENT_TIMESTAMP),
('ca7a1060-0000-4000-8000-000000000208', 'Grok', 'site',
 '{"domains":["grok.com"]}', TRUE, CURRENT_TIMESTAMP),
('ca7a1060-0000-4000-8000-000000000210', 'Poe', 'site',
 '{"domains":["poe.com"]}', TRUE, CURRENT_TIMESTAMP),
('ca7a1060-0000-4000-8000-000000000214', 'Meta AI', 'site',
 '{"domains":["meta.ai"]}', TRUE, CURRENT_TIMESTAMP),
('ca7a1060-0000-4000-8000-000000000215', 'Hugging Face Chat', 'site',
 '{"urls":["https://huggingface.co/chat"]}', TRUE, CURRENT_TIMESTAMP),
-- Sites de comunicação (C4; as versões web dos mensageiros fazem parte do grupo).
('ca7a1060-0000-4000-8000-000000000211', 'WhatsApp Web', 'site',
 '{"domains":["web.whatsapp.com"]}', TRUE, CURRENT_TIMESTAMP),
('ca7a1060-0000-4000-8000-000000000212', 'Telegram Web', 'site',
 '{"domains":["web.telegram.org"]}', TRUE, CURRENT_TIMESTAMP),
('ca7a1060-0000-4000-8000-000000000213', 'Discord (web)', 'site',
 '{"domains":["discord.com"]}', TRUE, CURRENT_TIMESTAMP),
('ca7a1060-0000-4000-8000-000000000216', 'Slack (web)', 'site',
 '{"domains":["app.slack.com"]}', TRUE, CURRENT_TIMESTAMP),
('ca7a1060-0000-4000-8000-000000000217', 'Messenger (web)', 'site',
 '{"domains":["messenger.com"]}', TRUE, CURRENT_TIMESTAMP),
('ca7a1060-0000-4000-8000-000000000218', 'Microsoft Teams (web)', 'site',
 '{"domains":["teams.microsoft.com","teams.live.com"]}', TRUE, CURRENT_TIMESTAMP),
-- Extensões de IA do VS Code (C3; RF-30; CT-083).
('ca7a1060-0000-4000-8000-000000000301', 'GitHub Copilot (VS Code)', 'extensao',
 '{"extension_ids":["GitHub.copilot","GitHub.copilot-chat"]}', TRUE, CURRENT_TIMESTAMP),
('ca7a1060-0000-4000-8000-000000000305', 'Amazon Q (VS Code)', 'extensao',
 '{"extension_ids":["AmazonWebServices.amazon-q-vscode"]}', TRUE, CURRENT_TIMESTAMP),
('ca7a1060-0000-4000-8000-000000000306', 'Cline (VS Code)', 'extensao',
 '{"extension_ids":["saoudrizwan.claude-dev"]}', TRUE, CURRENT_TIMESTAMP),
('ca7a1060-0000-4000-8000-000000000307', 'Continue (VS Code)', 'extensao',
 '{"extension_ids":["Continue.continue"]}', TRUE, CURRENT_TIMESTAMP),
('ca7a1060-0000-4000-8000-000000000308', 'Windsurf/Codeium (VS Code)', 'extensao',
 '{"extension_ids":["Codeium.codeium"]}', TRUE, CURRENT_TIMESTAMP),
('ca7a1060-0000-4000-8000-000000000309', 'Tabnine (VS Code)', 'extensao',
 '{"extension_ids":["TabNine.tabnine-vscode"]}', TRUE, CURRENT_TIMESTAMP),
-- Extensões de IA de navegador (C3). Os ids da Chrome Web Store ainda não foram conferidos
-- com uma instalação real, então o item entra sem regra e a T24 só o reconhece depois que a
-- equipe confirmar o id; o nome já aparece no catálogo e nos presets do sistema.
('ca7a1060-0000-4000-8000-000000000310', 'Sider (navegador)', 'extensao',
 '{}', TRUE, CURRENT_TIMESTAMP),
('ca7a1060-0000-4000-8000-000000000311', 'Monica (navegador)', 'extensao',
 '{}', TRUE, CURRENT_TIMESTAMP),
('ca7a1060-0000-4000-8000-000000000312', 'Merlin (navegador)', 'extensao',
 '{}', TRUE, CURRENT_TIMESTAMP),
('ca7a1060-0000-4000-8000-000000000313', 'MaxAI (navegador)', 'extensao',
 '{}', TRUE, CURRENT_TIMESTAMP),
-- Sinais gerais do RN-19, na ordem da regra.
('ca7a1060-0000-4000-8000-000000000401', 'Janela oculta da captura de tela', 'sinal_geral',
 '{}', TRUE, CURRENT_TIMESTAMP),
('ca7a1060-0000-4000-8000-000000000402', 'Acesso remoto', 'sinal_geral',
 '{"process_names":["AnyDesk.exe","TeamViewer.exe","rustdesk.exe","remoting_host.exe","parsecd.exe","vncviewer.exe","winvnc.exe","tvnserver.exe","uvnc_service.exe"],"signers":["AnyDesk Software GmbH","philandro Software GmbH","TeamViewer Germany GmbH","Parsec Cloud, Inc."]}',
 TRUE, CURRENT_TIMESTAMP),
('ca7a1060-0000-4000-8000-000000000403', 'Máquina virtual', 'sinal_geral',
 '{"process_names":["VirtualBox.exe","VirtualBoxVM.exe","vmware.exe","vmplayer.exe","vmware-vmx.exe","vmconnect.exe","vmwp.exe","qemu-system-x86_64.exe","qemu-system-i386.exe","WindowsSandbox.exe","WindowsSandboxClient.exe"]}',
 TRUE, CURRENT_TIMESTAMP),
('ca7a1060-0000-4000-8000-000000000404', 'Troca de rede', 'sinal_geral',
 '{}', TRUE, CURRENT_TIMESTAMP),
('ca7a1060-0000-4000-8000-000000000405', 'Proxy', 'sinal_geral',
 '{}', TRUE, CURRENT_TIMESTAMP),
('ca7a1060-0000-4000-8000-000000000406', 'Monitor adicional', 'sinal_geral',
 '{}', TRUE, CURRENT_TIMESTAMP),
('ca7a1060-0000-4000-8000-000000000407', 'Cliente encerrado ou sem sinal de presença por mais de 15 segundos', 'sinal_geral',
 '{}', TRUE, CURRENT_TIMESTAMP),
('ca7a1060-0000-4000-8000-000000000408', 'Adulteração do cliente ou da fila local', 'sinal_geral',
 '{}', TRUE, CURRENT_TIMESTAMP),
('ca7a1060-0000-4000-8000-000000000409', 'Alteração do relógio', 'sinal_geral',
 '{}', TRUE, CURRENT_TIMESTAMP),
('ca7a1060-0000-4000-8000-000000000410', 'Bloqueio ou troca da sessão do Windows', 'sinal_geral',
 '{}', TRUE, CURRENT_TIMESTAMP),
('ca7a1060-0000-4000-8000-000000000411', 'Depurador', 'sinal_geral',
 '{}', TRUE, CURRENT_TIMESTAMP),
('ca7a1060-0000-4000-8000-000000000412', 'Usuário do Windows diferente do usuário SUAP', 'sinal_geral',
 '{}', TRUE, CURRENT_TIMESTAMP),
('ca7a1060-0000-4000-8000-000000000413', 'Conexão simultânea do mesmo participante', 'sinal_geral',
 '{}', TRUE, CURRENT_TIMESTAMP),
-- Sinal geral decidido depois da RN-19 (PT-PD-12, 0312-Q4): navegador não suportado gera
-- alerta sempre. `original_names` cobre a versão portátil com o executável renomeado.
('ca7a1060-0000-4000-8000-000000000414', 'Navegador não suportado', 'sinal_geral',
 '{"process_names":["firefox.exe","opera.exe"],"original_names":["firefox.exe","Opera.exe"]}',
 TRUE, CURRENT_TIMESTAMP);

-- Presets do sistema (0312-C8): autor `sistema`, sem `autor_id`, disponíveis para qualquer
-- professor, que usa ou copia e edita (RN-20). C5 (acesso remoto) e C6 (máquina virtual) não
-- entram, porque já são sinais gerais e valem em toda sessão.
INSERT INTO presets_blacklist (id, nome, autor_tipo, autor_id, origem_preset_id, criado_em) VALUES
('ca7a1060-0000-4000-8000-000000000901', 'Prova sem IA', 'sistema', NULL, NULL, CURRENT_TIMESTAMP),
('ca7a1060-0000-4000-8000-000000000902', 'Prova sem IA e sem comunicação', 'sistema', NULL, NULL, CURRENT_TIMESTAMP);

-- "Prova sem IA" leva C1, C2 e C3; "Prova sem IA e sem comunicação" leva também o C4.
WITH grupo (item_id, grupo) AS (
    VALUES
        ('ca7a1060-0000-4000-8000-000000000101'::uuid, 'C1'),
        ('ca7a1060-0000-4000-8000-000000000102'::uuid, 'C1'),
        ('ca7a1060-0000-4000-8000-000000000103'::uuid, 'C1'),
        ('ca7a1060-0000-4000-8000-000000000104'::uuid, 'C1'),
        ('ca7a1060-0000-4000-8000-000000000106'::uuid, 'C1'),
        ('ca7a1060-0000-4000-8000-000000000110'::uuid, 'C1'),
        ('ca7a1060-0000-4000-8000-000000000111'::uuid, 'C1'),
        ('ca7a1060-0000-4000-8000-000000000112'::uuid, 'C1'),
        ('ca7a1060-0000-4000-8000-000000000113'::uuid, 'C1'),
        ('ca7a1060-0000-4000-8000-000000000114'::uuid, 'C1'),
        ('ca7a1060-0000-4000-8000-000000000115'::uuid, 'C1'),
        ('ca7a1060-0000-4000-8000-000000000201'::uuid, 'C2'),
        ('ca7a1060-0000-4000-8000-000000000202'::uuid, 'C2'),
        ('ca7a1060-0000-4000-8000-000000000203'::uuid, 'C2'),
        ('ca7a1060-0000-4000-8000-000000000204'::uuid, 'C2'),
        ('ca7a1060-0000-4000-8000-000000000206'::uuid, 'C2'),
        ('ca7a1060-0000-4000-8000-000000000207'::uuid, 'C2'),
        ('ca7a1060-0000-4000-8000-000000000208'::uuid, 'C2'),
        ('ca7a1060-0000-4000-8000-000000000210'::uuid, 'C2'),
        ('ca7a1060-0000-4000-8000-000000000214'::uuid, 'C2'),
        ('ca7a1060-0000-4000-8000-000000000215'::uuid, 'C2'),
        ('ca7a1060-0000-4000-8000-000000000301'::uuid, 'C3'),
        ('ca7a1060-0000-4000-8000-000000000305'::uuid, 'C3'),
        ('ca7a1060-0000-4000-8000-000000000306'::uuid, 'C3'),
        ('ca7a1060-0000-4000-8000-000000000307'::uuid, 'C3'),
        ('ca7a1060-0000-4000-8000-000000000308'::uuid, 'C3'),
        ('ca7a1060-0000-4000-8000-000000000309'::uuid, 'C3'),
        ('ca7a1060-0000-4000-8000-000000000310'::uuid, 'C3'),
        ('ca7a1060-0000-4000-8000-000000000311'::uuid, 'C3'),
        ('ca7a1060-0000-4000-8000-000000000312'::uuid, 'C3'),
        ('ca7a1060-0000-4000-8000-000000000313'::uuid, 'C3'),
        ('ca7a1060-0000-4000-8000-000000000107'::uuid, 'C4'),
        ('ca7a1060-0000-4000-8000-000000000108'::uuid, 'C4'),
        ('ca7a1060-0000-4000-8000-000000000109'::uuid, 'C4'),
        ('ca7a1060-0000-4000-8000-000000000116'::uuid, 'C4'),
        ('ca7a1060-0000-4000-8000-000000000117'::uuid, 'C4'),
        ('ca7a1060-0000-4000-8000-000000000118'::uuid, 'C4'),
        ('ca7a1060-0000-4000-8000-000000000211'::uuid, 'C4'),
        ('ca7a1060-0000-4000-8000-000000000212'::uuid, 'C4'),
        ('ca7a1060-0000-4000-8000-000000000213'::uuid, 'C4'),
        ('ca7a1060-0000-4000-8000-000000000216'::uuid, 'C4'),
        ('ca7a1060-0000-4000-8000-000000000217'::uuid, 'C4'),
        ('ca7a1060-0000-4000-8000-000000000218'::uuid, 'C4')
), preset (id, grupos) AS (
    VALUES
        ('ca7a1060-0000-4000-8000-000000000901'::uuid, ARRAY['C1', 'C2', 'C3']),
        ('ca7a1060-0000-4000-8000-000000000902'::uuid, ARRAY['C1', 'C2', 'C3', 'C4'])
)
INSERT INTO itens_preset (id, preset_id, catalogo_item_id, tipo_item_livre, valor_livre)
SELECT gen_random_uuid(), preset.id, grupo.item_id, NULL, NULL
FROM preset
JOIN grupo ON grupo.grupo = ANY (preset.grupos);
