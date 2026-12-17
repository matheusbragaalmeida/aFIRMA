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
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/regras-negocio")
public class ControleRegrasNegocio {
    private final SessaoPasskey sessoes;
    private final ConfiguracaoPasskey.OrigemPasskey origem;
    private final RegrasNegocio regras;

    public ControleRegrasNegocio(SessaoPasskey sessoes, ConfiguracaoPasskey.OrigemPasskey origem, RegrasNegocio regras) {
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
    public RegrasNegocio.Rascunho obter(HttpServletRequest pedido, HttpServletResponse resposta, @PathVariable UUID id) {
        exigirAcesso(pedido, resposta, false);
        return regras.obter(id);
    }

    @PutMapping("/{id}")
    public RegrasNegocio.Rascunho salvar(HttpServletRequest pedido, HttpServletResponse resposta, @PathVariable UUID id,
            @RequestBody Edicao entrada) {
        exigirAcesso(pedido, resposta, true);
        return regras.salvar(id, entrada.revisao(), entrada.bpmn());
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
    public record Edicao(long revisao, String bpmn) {}
}
