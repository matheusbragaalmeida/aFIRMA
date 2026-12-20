# Recuperar uma mudança crítica

Use este roteiro antes de alterar persistência, login, passkeys, assinatura, entrega de mensagens, integrações, imagens, certificados ou configuração de implantação. Uma mudança apenas editorial pode registrar no PR o motivo do baixo risco e o commit a reverter.

## Antes de liberar

Registre no PR quem conduz a recuperação e quem autoriza a operação. Anote o SHA anterior **verificado em funcionamento**, digest da imagem que roda, versão da configuração e dos contratos externos, ambiente, dependências, janela máxima de indisponibilidade e perda de dados tolerada. Identifique a cópia validada do banco e dos objetos pelo identificador, data e último ensaio de restauração. Não copie segredos. Sem referência confiável ou sem restauração viável para uma alteração destrutiva, suspenda a liberação.

## Ao detectar a falha

1. O operador interrompe a expansão se a instância não ficar saudável no prazo acordado, se login ou leitura falhar ou se houver divergência de documento, duplicidade ou recusa de esquema. Registre hora, alcance e última operação confirmada. Preserve os logs privados, histórico e volumes.
2. Isole a versão defeituosa. Solicite autorização do responsável pelo ambiente para cortar tráfego, pausar consumidores, trocar imagem ou configuração e reabrir escritas. Se houver risco de corromper dados, não continue a gravar. Registre quem autorizou e quando.
3. Compare a revisão anterior com o **estado atual** de banco, arquivos, filas e fornecedores. Escolha abaixo. Se a verificação falhar ou atingir o limite de tempo, pare, mantenha o isolamento e escale ao mantenedor e responsável pelos dados.

| Evidência | Decisão |
| --- | --- |
| Configuração inválida e contratos intactos | Restaure a configuração versionada, valide a sintaxe e suba uma instância isolada antes de devolver tráfego. |
| Regressão de código com dados e contratos ainda compatíveis | Reimplante o digest conhecido, confira o SHA e o comportamento. Prepare a reversão do commit em PR separado. |
| Estrutura desconhecida ou cliente antigo incapaz de ler os dados novos | Bloqueie a troca de binário. Consulte [compatibilidade](DATABASE.md#inicialização-sem-migrações) e [#326](https://github.com/matheusbragaalmeida/aFIRMA/issues/326). Prefira corrigir a versão atual e validar numa cópia. Não renomeie campos ou execute conversões improvisadas. |
| Perda ou corrupção confirmada | Restaure uma cópia em ambiente isolado, alinhe banco e objetos no mesmo ponto e reconcilie as escritas posteriores. Compare contagens, vínculos, histórico, assinaturas e hashes dos documentos. Substituir a base exige aceite explícito do dono dos dados para a perda calculada e preservação do estado anterior. |

## Antes de retomar

- Para cada convite, associe envelope, destinatário, canal, horário e identificador do provedor ao histórico. Uma mensagem aceita externamente pode não ter registro local se a transação falhou. Não reenvie em caso de dúvida. Bloqueie duplicatas e peça autorização específica para compensar ou reenviar somente falhas confirmadas. Consulte [#292](https://github.com/matheusbragaalmeida/aFIRMA/issues/292). Voltar o código não recolhe mensagens nem desfaz assinaturas.
- Confira a saúde dos serviços e a versão servida. Entre com uma conta de ensaio, saia e volte com passkey. Confira que só vê a empresa esperada. Leia um envelope conhecido, compare o documento e seu histórico com a referência. Em ambiente isolado, salve um rascunho fictício, recarregue e confira uma única alteração sem notificação externa.
- Retome gradualmente. Monitore falhas, fila, duplicatas e integridade na janela acordada. Registre duração, perda efetiva, evidência, decisão e pendências no incidente. Se algum sinal reaparecer, interrompa a retomada.

## Ensaio de 19/12/2026

Base `c5ed674`, Ubuntu no WSL 2. Contêineres descartáveis com rede desativada, sem portas publicadas nem volumes de QA. Tempos de uma execução medidos por relógio monotônico em torno de cada comando Docker. Não definem prazo de recuperação.

### Configuração

Use a imagem `nginx@sha256:25a0ee122bb000ec1286aa01f6dd34c8e01fb1a2c730e723398c513093cdc2c8`. Envie o arquivo pela entrada padrão de uma instância nova em cada chamada.

```bash
conferir() {
  docker run --rm --network none -i --entrypoint sh nginx@sha256:25a0ee122bb000ec1286aa01f6dd34c8e01fb1a2c730e723398c513093cdc2c8 \
    -c 'cat >/etc/nginx/conf.d/default.conf && nginx -t'
}
sed 's/listen 8080/listen 99999/' docker/dev-nginx.conf | conferir
conferir < docker/dev-nginx.conf
```

A primeira chamada recusou a porta em 0,515 s (saída 1). Interrompemos a promoção e reaplicamos o original em outra instância. Sintaxe aceita em 0,416 s (saída 0). Não medimos tráfego ou disponibilidade.

### Compatibilidade

Usamos `postgres@sha256:5bf055c7e002b432aea71501b03b09c53097f68e4456a87529efb48637fae579` com dados em memória. Em duas sessões independentes de psql com ON_ERROR_STOP, criamos uma visão temporária chamada GLOBAL com o marcador ensaio-337 e três campos bytea nulos. Executamos apenas o primeiro bloco de [estrutura-global.sql](src/main/resources/db/estrutura-global.sql), antes de @@. Para reproduzir, use um PostgreSQL 18 descartável e isolado, sem conexão a uma base existente.

```bash
# A variável PG_ENSAIO deve identificar apenas o contêiner descartável.
for tipo in text 'varchar(63)'; do
  {
    printf '%s\n' "CREATE TEMP VIEW \"GLOBAL\" AS SELECT 'ensaio-337'::$tipo AS \"GlobalUsuarioSms\", NULL::bytea AS \"GlobalSenhaSms\", NULL::bytea AS \"GlobalCertificadoDigital\", NULL::bytea AS \"GlobalSenhaCertificadoDigital\";"
    sed '/^@@/,$d' src/main/resources/db/estrutura-global.sql
    echo 'SELECT "GlobalUsuarioSms" FROM "GLOBAL";'
  } | docker exec -i "${PG_ENSAIO:?}" psql -XAt -v ON_ERROR_STOP=1 -U postgres
done
```

Com text, a guarda recusou GlobalUsuarioSms em 0,158 s (saída 3). Suspendemos a troca de versão. Em nova sessão com varchar(63), a guarda passou e a leitura retornou ensaio-337 em 0,153 s (saída 0). As visões desapareceram com as sessões. Não houve conversão, restauração real, alteração de tabela, prova de login ou envio a terceiros.
