package com.afirma.assina;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import tools.jackson.databind.JsonNode;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Controller
class ControleInstalacao {
    private static final String COOKIE_CADASTRO = "afirma_instalacao_passkey";
    private final ServicoInstalacao instalacao;
    private final ControleServicosLocais controle;
    private final WhatsappInstalacao whatsapp;
    private final ReinicioAmbienteInstalacao reinicioAmbiente;
    private final CadastroPasskey cadastroPasskey;
    private final SessaoPasskey sessoes;
    private final ObjectMapper json;

    @Value("${APP_INSTALACAO_DOCUSEAL_PUBLICO:}")
    private String docusealPublico;

    @Value("${APP_INSTALACAO_CHATWOOT_PUBLICO:}")
    private String chatwootPublico;

    @Value("${APP_INSTALACAO_MATHESAR_PUBLICO:}")
    private String mathesarPublico;

    @Value("${APP_INSTALACAO_SMS_ANDROID:}")
    private String smsAndroid;

    @Value("${APP_INSTALACAO_SMS_TOKEN:}")
    private String smsToken;

    private final ProgressoInstalacao progresso;
    private final DestinosInstalacao destinos;

    ControleInstalacao(ProgressoInstalacao progresso, DestinosInstalacao destinos, ControleServicosLocais controle, ServicoInstalacao instalacao,
            SessaoPasskey sessoes, ObjectMapper json,
            CadastroPasskey cadastroPasskey, WhatsappInstalacao whatsapp, ReinicioAmbienteInstalacao reinicioAmbiente) {
        this.progresso = progresso;
        this.destinos = destinos;
        this.controle = controle;
        this.instalacao = instalacao;
        this.whatsapp = whatsapp;
        this.reinicioAmbiente = reinicioAmbiente;
        this.sessoes = sessoes;
        this.json = json;
        this.cadastroPasskey = cadastroPasskey;
    }

    @GetMapping("/instalacao")
    String pagina(Model modelo, HttpServletResponse resposta) {
        resposta.setHeader(HttpHeaders.CACHE_CONTROL, CacheControl.noStore().getHeaderValue());
        var estado = controle.estado();
        modelo.addAttribute("controleLocal", estado.startsWith("ATIVO"));
        modelo.addAttribute("recuperarMathesar", estado.startsWith("ATIVO ") ? estado.substring(6) : "");
        modelo.addAttribute("smsAndroid", smsAndroid);
        modelo.addAttribute("smsToken", smsToken);
        modelo.addAttribute("reinicioAmbienteDisponivel", reinicioAmbiente.disponivel());
        modelo.addAttribute("docusealPublico", docusealPublico);
        modelo.addAttribute("chatwootPublico", chatwootPublico);
        modelo.addAttribute("reinicioChatwootDisponivel", instalacao.reinicioChatwootDisponivel());
        modelo.addAttribute("mathesarPublico", mathesarPublico);
        return "paginas/acesso/instalacao";
    }

    @PostMapping(value = "/api/instalacao/estado", params = "progresso")
    ResponseEntity<String> progresso(HttpServletRequest pedido) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).contentType(MediaType.APPLICATION_JSON)
                .body(progresso.consultar(pedido));
    }

    @PostMapping(value = "/api/instalacao/estado", params = "prontidao")
    ResponseEntity<java.util.Map<String,Object>> prontidao(HttpServletRequest pedido) {
        String id = pedido.getParameter("prontidao");
        if (instalacao.situacao().etapas().stream().noneMatch(e -> e.servico().equals(id)
                && "PENDENTE".equals(e.estado()) && e.motivo() != null && e.motivo().startsWith("Dados locais excluídos")))
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(java.util.Map.of(
                "estado", destinos.prontidao(id), "horario", System.currentTimeMillis()));
    }

    @PostMapping("/api/instalacao/estado")
    ResponseEntity<ServicoInstalacao.Situacao> estado() {
        return semCache(instalacao.situacao());
    }

    @PostMapping("/api/instalacao/reiniciar")
    ResponseEntity<?> reiniciar(
            HttpServletRequest pedido, @RequestBody(required = false) ConfirmacaoLimpeza confirmacao) {
        String comando = "estado".equals(pedido.getParameter("acao")) ? "ESTADO" : "REINICIAR";
        if ("REINICIAR".equals(comando) && (confirmacao == null || !"APAGAR INSTALAÇÃO".equals(confirmacao.texto())))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Confirme a exclusão dos dados da instalação.");
        String segredo = pedido.getHeader("X-Guia");
        if (segredo != null && !segredo.matches("[a-f0-9]{64}"))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        String retorno = reinicioAmbiente.consultar(comando + (segredo == null ? "" : " " + segredo));
        if ("INVALIDO".equals(retorno)) throw new ResponseStatusException(HttpStatus.CONFLICT);
        if (segredo != null && comando.equals("ESTADO"))
            return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(json.readTree(retorno));
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(java.util.Map.of("estado", retorno));
    }

    @PostMapping(value = "/api/instalacao", consumes = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<ServicoInstalacao.Situacao> executar(
            HttpServletRequest pedido) throws IOException {
        byte[] dados = pedido.getInputStream().readNBytes(8193);
        if (dados.length > 8192)
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "O cadastro excede o tamanho permitido.");
        ServicoInstalacao.Pedido entrada;
        try {
            entrada = json.readValue(dados, ServicoInstalacao.Pedido.class);
        } catch (JacksonException erro) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cadastro inválido.");
        }
        if (entrada == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cadastro inválido.");
        if (pedido.getParameter("canais") != null) {
            if (entrada.pularAndroid() == null || entrada.whatsappConectado() == null)
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Confirme as opções de SMS e WhatsApp.");
            return semCache(instalacao.confirmarCanais(entrada));
        }
        return semCache(instalacao.executar(entrada, (id, destino) -> confirmado(pedido, id, destino)));
    }

    private record Confirmacao(DestinosInstalacao.Destino destino, long limite) {}

    private boolean confirmado(HttpServletRequest pedido, String id, DestinosInstalacao.Destino destino) {
        var sessao = pedido.getSession(false);
        return sessao != null && sessao.getAttribute("vinculo." + id) instanceof Confirmacao prova
                && prova.limite() > System.currentTimeMillis() && prova.destino().equals(destino);
    }

    @PostMapping(value = "/api/instalacao/vincular", params = "destino", consumes = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<?> confirmarDestino(HttpServletRequest pedido, @RequestBody AutenticacaoDestino.Entrada entrada) {
        var destino = destinos.resolver(entrada.destino());
        if ("LOCAL".equals(destino.modo()) && !destino.base().equals(entrada.destino().endereco()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Confira novamente o endereço local.");
        String id = entrada.destino().servico();
        String chave = "vinculo." + id;
        var sessao = pedido.getSession();
        sessao.removeAttribute(chave);
        AutenticacaoDestino.conferir(entrada, destino, json);
        sessao.setAttribute(chave, new Confirmacao(destino, System.currentTimeMillis() + Duration.ofMinutes(15).toMillis()));
        ProgressoInstalacao.emitir(id, "vinculo", "concluido", "Acesso confirmado.");
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(java.util.Map.of("confirmado", true));
    }

    @PostMapping(value = "/api/instalacao/destino", consumes = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<?> testarDestino(
            HttpServletRequest pedido,
            @RequestBody DestinosInstalacao.Escolha escolha) {
        if ("operaton".equals(pedido.getParameter("salvar")))
            return semCache(instalacao.alterarOperaton(escolha));
        if ("n8n".equals(pedido.getParameter("salvar"))) {
            var destino = destinos.resolver(escolha);
            if (destino.exigeVinculo() && !confirmado(pedido, "n8n", destino))
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Confirme o acesso ao n8n.");
            return semCache(instalacao.alterarN8n(escolha));
        }
        instalacao.testarDestino(escolha);
        ProgressoInstalacao.emitir(escolha.servico(), "teste", "concluido", "Servidor acessível.");
        var resposta = ResponseEntity.noContent().cacheControl(CacheControl.noStore());
        if ("LOCAL".equals(escolha.modo()) && ServicoInstalacao.exigeConta(escolha.servico()))
            resposta.header("X-Destino-Local", destinos.resolver(escolha).base());
        return resposta.build();
    }

    @PostMapping(value = "/api/instalacao/n8n", consumes = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<Void> testarN8n(@RequestBody N8nInstalacao.Escolha escolha) {
        instalacao.testarN8n(escolha);
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
    }

    @PostMapping(value = "/api/instalacao/sms", consumes = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<TesteSms> testarSms(@RequestBody CredenciaisSms credenciais) {
        ProgressoInstalacao.etapa("sms", "teste", "Verificando o acesso ao Android.");
        var resultado = instalacao.testarSms(credenciais.usuarioSms(), credenciais.senhaSms());
        boolean conectado = "PRONTO".equals(resultado.estado());
        ProgressoInstalacao.emitir("sms", "teste", conectado ? "concluido" : "acao",
                conectado ? "Conexão confirmada." : "Confira o acesso ao Android.");
        String mensagem = conectado ? "Conexão confirmada. O servidor SMS reconheceu seu Android." : resultado.motivo();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(new TesteSms(conectado, mensagem));
    }

    private record CredenciaisSms(String usuarioSms, String senhaSms) {}
    private record TesteSms(boolean conectado, String mensagem) {}

    @PostMapping(value = "/api/instalacao/whatsapp", consumes = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<WhatsappInstalacao.Situacao> whatsapp(
            HttpServletRequest pedido,
            @RequestBody PedidoWhatsapp operacao) {
        if (pedido.getParameter("consulta") != null && !"ESTADO".equals(operacao.acao()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        ProgressoInstalacao.etapa("whatsapp", "conexao", "Consultando a conexão.");
        var situacao = whatsapp.operar(operacao.acao());
        ProgressoInstalacao.emitir("whatsapp", "conexao", "concluido", "Consulta concluída. Confira a conexão no guia.");
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(situacao);
    }

    private record PedidoWhatsapp(String acao) {}

    @PostMapping(value = "/api/instalacao/local", consumes = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<ServicoInstalacao.Situacao> operarLocal(@RequestBody ServicoInstalacao.OperacaoLocal dados) {
        return semCache(instalacao.operarLocal(dados, controle));
    }

    @PostMapping(value = "/api/instalacao/vincular", params = "!destino", consumes = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<ServicoInstalacao.Situacao> vincular(@RequestBody ServicoInstalacao.PedidoVinculo credenciais) {
        return semCache(instalacao.vincular(credenciais));
    }

    @PostMapping(value = "/api/instalacao/chatwoot", consumes = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<ServicoInstalacao.VinculoChatwoot> vincularChatwoot(@RequestBody ServicoInstalacao.PedidoChatwoot credenciais) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(instalacao.vincularChatwoot(credenciais));
    }

    @PostMapping(value = "/api/instalacao/chatwoot/reiniciar", consumes = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<ServicoInstalacao.Situacao> reiniciarChatwoot(@RequestBody ConfirmacaoLimpeza confirmacao) {
        return semCache(instalacao.reiniciarChatwoot(confirmacao == null ? null : confirmacao.texto()));
    }

    private record ConfirmacaoLimpeza(String texto) {}

    @PostMapping("/api/instalacao/passkey/opcoes")
    ResponseEntity<String> opcoesPasskey() {
        String convite = instalacao.prepararPasskey();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.SET_COOKIE, sessoes.cookie(COOKIE_CADASTRO, convite, Duration.ofMinutes(5)).toString())
                .body(cadastroPasskey.opcoes(convite));
    }

    @PostMapping(value = "/api/instalacao/passkey", consumes = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<Void> cadastrarPasskey(
            @RequestBody JsonNode credencial, HttpServletRequest pedido) {
        if (!instalacao.situacao().servicosProntos())
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Conclua a configuração dos serviços.");
        if (!credencial.isObject())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Informe a passkey.");
        var registro = cadastroPasskey.cadastrar(SessaoPasskey.lerCookie(pedido, COOKIE_CADASTRO), credencial.toString());
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore())
                .header(HttpHeaders.SET_COOKIE, sessoes.abrir(pedido, registro.usuario(), registro.credencial()),
                        sessoes.cookie(COOKIE_CADASTRO, "", Duration.ZERO).toString())
                .build();
    }

    private static ResponseEntity<ServicoInstalacao.Situacao> semCache(ServicoInstalacao.Situacao dados) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(dados);
    }
}
