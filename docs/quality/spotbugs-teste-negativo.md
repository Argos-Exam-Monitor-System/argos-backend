# Teste negativo controlado do SpotBugs (SPEC-021)

Procedimento que comprova que o SpotBugs reprova o `verify`. Saiu do README na T43-backend sem mudança de conteúdo.

Use um checkout separado contendo a implementação da SPEC-021. Na raiz desse checkout,
crie temporariamente
`application/src/main/java/br/edu/argos/config/SpotBugsFailureProbe.java`:

```java
package br.edu.argos.config;

public final class SpotBugsFailureProbe {

  public int length() {
    String value = null;
    return value.length();
  }
}
```

Execute, com Docker disponível:

```bash
./mvnw clean verify > /tmp/argos-spotbugs-negative.log 2>&1
result=$?
printf 'Exit code: %s\n' "$result"
rg 'NP_ALWAYS_NULL|SpotBugsFailureProbe|BUILD FAILURE|Tests run:' /tmp/argos-spotbugs-negative.log
```

O esperado é compilação, Spotless, Checkstyle e testes aprovados; depois, SpotBugs
reprova `SpotBugsFailureProbe.length()` por `NP_ALWAYS_NULL` e
`NP_LOAD_OF_KNOWN_NULL_VALUE`, com código de saída 1.
A classe não é componente Spring, não é chamada pelos testes e fica em `application`,
para que a suíte existente termine antes da falha de análise. Confirme também que
HTML/XML agregados existem apesar da falha posterior. Remova **somente** esse arquivo
temporário e repita `./mvnw clean verify`; o build deve passar e não deve restar
`SpotBugsFailureProbe.class` em `target/` após o `clean`.

Para a comprovação remota, depois que a implementação válida estiver disponível,
prepare uma branch exclusiva `test/spotbugs-negative-21` em checkout separado, baseada
nessa implementação. Acrescente somente a fixture acima, execute a validação local e,
mediante ação explícita do responsável, faça commit/push dessa branch e abra um PR de
teste contra `develop`. Confira que o check `verify` falha em `spotbugs:check`, que os
testes/estilo passam e que o artefato contém HTML/XML. Registre URL da execução, SHA,
categoria e log para T42. Feche o PR sem merge e remova a branch de teste. O defeito
não deve ser incluído no PR da implementação. Nenhum commit, push ou PR de teste é
feito automaticamente por esse procedimento.

Sequência remota exata, a ser executada manualmente pelo responsável **depois que o
PR válido desta implementação estiver integrado à `develop`**:

```bash
git fetch origin
git worktree add ../argos-backend-spotbugs-negative \
  -b test/spotbugs-negative-21 origin/develop
cd ../argos-backend-spotbugs-negative
```

Crie o arquivo com o conteúdo acima, execute o build negativo e confira sua causa.
Somente para o PR de teste, execute manualmente:

```bash
git add application/src/main/java/br/edu/argos/config/SpotBugsFailureProbe.java
git commit -m "test: comprovar bloqueio do SpotBugs (nao integrar)"
git push -u origin test/spotbugs-negative-21
cat > /tmp/argos-spotbugs-negative-pr.md <<'EOF'
PR de teste da SPEC-021. NÃO INTEGRAR.

Esperado: compilação, estilo e testes passam; SpotBugs detecta NP_ALWAYS_NULL
em SpotBugsFailureProbe.length() e reprova verify. HTML/XML devem continuar
no artefato jacoco-coverage-report. Registrar execução, SHA e log para T42.
Fechar sem merge após a conferência.
EOF
gh pr create --base develop --head test/spotbugs-negative-21 \
  --title "test: comprovar falha do SpotBugs — nao integrar" \
  --body-file /tmp/argos-spotbugs-negative-pr.md
gh pr checks test/spotbugs-negative-21 --watch
```

No Actions, abra o log da etapa Maven e confirme `spotbugs:check`, `NP_ALWAYS_NULL`,
testes sem falhas e ausência de falha de estilo; baixe o artefato e abra o HTML/XML.
Guarde o link da execução e o SHA do commit de teste. Depois feche sem merge:

```bash
gh pr close test/spotbugs-negative-21 --delete-branch
```

Esses comandos remotos são instruções, não evidência de execução. O checkout
principal deve continuar sem a fixture; o worktree de teste pode ser removido pelo
responsável depois de guardar as evidências.

As evidências reais, limitações e pendências remotas ficam no
[registro da SPEC-021](../specs/021-jacoco-analise-estatica-ci.md#11-registro-de-implementação).
A issue só termina após CI remoto, download, teste negativo remoto, revisão e integração.
