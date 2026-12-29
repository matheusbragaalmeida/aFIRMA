package com.afirma.assina;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/regras-negocio")
public class ControleRegrasNegocio {
    private final SessaoPasskey sessoes;
    private final ConfiguracaoPasskey.OrigemPasskey origem;
    private final RegrasNegocio regras;
    private final CatalogoBpmn catalogo;
    private final AcessoEngenharia engenharia;

    public ControleRegrasNegocio(SessaoPasskey sessoes, ConfiguracaoPasskey.OrigemPasskey origem, RegrasNegocio regras,
                                 CatalogoBpmn catalogo, AcessoEngenharia engenharia) {
        this.catalogo = catalogo;
        this.engenharia = engenharia;
        this.sessoes = sessoes;
        this.origem = origem;
        this.regras = regras;
    }

    @GetMapping
    public List<RegrasNegocio.Resumo> listar(HttpServletRequest pedido, HttpServletResponse resposta) {
        exigirAcesso(pedido, resposta, false);
        return regras.listar();
    }

    @PostMapping
    public RegrasNegocio.Rascunho criar(HttpServletRequest pedido, HttpServletResponse resposta, @RequestBody NovaRegra entrada) {
        exigirAcesso(pedido, resposta, true);
        return regras.criar(entrada.nome());
    }

    @GetMapping("/{id}")
    public RegrasNegocio.Rascunho obter(HttpServletRequest pedido, HttpServletResponse resposta, @PathVariable UUID id,
            @RequestParam(defaultValue = "false") boolean publicada) {
        exigirAcesso(pedido, resposta, false);
        return respostaVisivel(publicada ? regras.publicada(id) : regras.obter(id));
    }

    private RegrasNegocio.Rascunho respostaVisivel(RegrasNegocio.Rascunho regra) {
        return new RegrasNegocio.Rascunho(regra.id(), regra.nome(), regra.chave(),
                VinculosBpmn.semRegistros(regra.bpmn()), regra.revisao());
    }

    @GetMapping("/{id}/catalogo")
    public Painel catalogo(HttpServletRequest pedido, HttpServletResponse resposta, @PathVariable UUID id,
            @RequestParam(defaultValue = "false") boolean publicada) {
        exigirAcesso(pedido, resposta, false);
        var regra = publicada ? regras.publicada(id) : regras.obter(id);
        boolean permitido = engenharia.permitido();
        var processo = ValidadorRegraBpmn.validar(regra.bpmn(), false);
        var recursos = catalogo.visiveis(permitido);
        var registros = VinculosBpmn.ler(processo).stream()
                .filter(v -> permitido || recursos.stream().anyMatch(r -> r.id().equals(v.recurso())))
                .map(v -> permitido ? v : new VinculosBpmn.Registro(v.etapa(), v.recurso(), v.versao(), 0, 0))
                .toList();
        return new Painel(recursos, registros, permitido && !publicada, regra.revisao(),
                permitido ? catalogo.sugerir(processo) : java.util.Map.of(),
                permitido ? ModeloOperaton.caminhosInstalados() : java.util.Map.of());
    }

    public record Painel(List<CatalogoBpmn.Recurso> recursos, List<VinculosBpmn.Registro> registros,
                         boolean editar, long revisao, java.util.Map<String, List<String>> sugestoes,
                         java.util.Map<String, ModeloOperaton.Caminho> caminhos) {}

    @GetMapping("/{id}/fontes/{etapa}/{recurso}")
    public FontesBpmn.Fonte fonte(HttpServletRequest pedido, HttpServletResponse resposta, @PathVariable UUID id,
            @PathVariable String etapa, @PathVariable String recurso) {
        exigirAcesso(pedido, resposta, false);
        if (!engenharia.permitido()) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        regras.obter(id);
        return FontesBpmn.ler(etapa, recurso, catalogo);
    }

    @PutMapping("/{id}")
    public RegrasNegocio.Rascunho salvar(HttpServletRequest pedido, HttpServletResponse resposta, @PathVariable UUID id,
            @RequestBody Edicao entrada) {
        var acesso = exigirAcesso(pedido, resposta, true);
        return respostaVisivel(regras.salvar(id, entrada.revisao(), entrada.bpmn(), entrada.vinculos(),
                acesso.usuario(), engenharia.permitido()));
    }

    @PostMapping("/{id}/publicar")
    public RegrasNegocio.Publicacao publicar(HttpServletRequest pedido, HttpServletResponse resposta, @PathVariable UUID id,
            @RequestBody Edicao entrada) {
        var acesso = exigirAcesso(pedido, resposta, true);
        return regras.publicar(id, entrada.revisao(), acesso.usuario());
    }

    private SessaoPasskey.Acesso exigirAcesso(HttpServletRequest pedido, HttpServletResponse resposta, boolean escrita) {
        resposta.setHeader("Cache-Control", "no-store");
        var acesso = sessoes.buscar(pedido);
        if (acesso == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        if (escrita && !origem.aceita(pedido.getHeader("Origin"))) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        return acesso;
    }

    public record NovaRegra(String nome) {}
    public record Edicao(long revisao, String bpmn, List<VinculosBpmn.Alteracao> vinculos) {}
}
