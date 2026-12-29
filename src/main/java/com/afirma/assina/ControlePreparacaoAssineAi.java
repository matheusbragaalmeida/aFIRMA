package com.afirma.assina;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Map;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/preparacao-assineai")
class ControlePreparacaoAssineAi {
    private final SessaoPasskey sessoes;
    private final ConfiguracaoPasskey.OrigemPasskey origem;
    private final ValidadorPedidoAssinatura validador;
    private final ServicoCamposPdf renderizador;
    private final ServicoPreparacaoAssineAi preparacao;

    ControlePreparacaoAssineAi(SessaoPasskey sessoes, ConfiguracaoPasskey.OrigemPasskey origem,
            ValidadorPedidoAssinatura validador, ServicoCamposPdf renderizador,
            ServicoPreparacaoAssineAi preparacao) {
        this.sessoes = sessoes;
        this.origem = origem;
        this.validador = validador;
        this.renderizador = renderizador;
        this.preparacao = preparacao;
    }

    @PostMapping("/descartar")
    ResponseEntity<Void> descartar(HttpServletRequest pedido, @RequestParam java.util.UUID requisicao) {
        preparacao.descartar(requisicao, exigirOrigem(pedido));
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/etapa")
    ResponseEntity<Void> etapa(HttpServletRequest pedido, @RequestParam java.util.UUID requisicao,
                               @RequestParam int de, @RequestParam int para) {
        preparacao.passo(requisicao, exigirOrigem(pedido), de, para);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/iniciar")
    ResponseEntity<Void> iniciar(HttpServletRequest pedido, @RequestParam java.util.UUID requisicao) {
        preparacao.iniciar(requisicao, exigirOrigem(pedido));
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/recursos")
    ResponseEntity<Map<String, Object>> recursos(HttpServletRequest pedido) {
        var acesso = exigirSessao(pedido);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(preparacao.recursos(acesso));
    }

    @PostMapping(value = "/paginas", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    ResponseEntity<Map<String, Integer>> paginas(HttpServletRequest pedido, @RequestParam MultipartFile pdf)
            throws Exception {
        exigirOrigem(pedido);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(Map.of("paginas", renderizador.paginas(validador.validarPdfParaPreparacao(pdf))));
    }

    @PostMapping(value = "/previsualizar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    ResponseEntity<byte[]> previsualizar(HttpServletRequest pedido, @RequestParam MultipartFile pdf,
            @RequestParam int pagina) throws Exception {
        exigirOrigem(pedido);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).contentType(MediaType.IMAGE_PNG)
                .body(renderizador.previsualizar(validador.validarPdfParaPreparacao(pdf), pagina));
    }

    @PostMapping(value = "/convites", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    ResponseEntity<ServicoPreparacaoAssineAi.Criado> convites(HttpServletRequest pedido,
            @RequestParam List<MultipartFile> pdfs, @RequestPart ServicoLoteAssinatura.Pedido dados,
            @RequestPart List<String> chaves) throws Exception {
        var acesso = exigirOrigem(pedido);
        return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore())
                .body(preparacao.criar(dados, pdfs, chaves, acesso));
    }

    private SessaoPasskey.Acesso exigirSessao(HttpServletRequest pedido) {
        var acesso = sessoes.buscar(pedido);
        if (acesso == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        return acesso;
    }

    private SessaoPasskey.Acesso exigirOrigem(HttpServletRequest pedido) {
        var acesso = exigirSessao(pedido);
        if (!origem.aceita(pedido.getHeader("Origin"))) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        return acesso;
    }
}
