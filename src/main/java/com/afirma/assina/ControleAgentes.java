package com.afirma.assina;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@Controller
public class ControleAgentes {
    private final ServicoAgentes agentes;
    private final SessaoPasskey sessoes;
    private final ServicoInstalacao instalacao;
    private final ConfiguracaoPasskey.OrigemPasskey origem;
    private final HttpServletRequest pedido;

    ControleAgentes(ServicoAgentes agentes, SessaoPasskey sessoes, ServicoInstalacao instalacao,
                    ConfiguracaoPasskey.OrigemPasskey origem, HttpServletRequest pedido) {
        this.agentes = agentes;
        this.sessoes = sessoes;
        this.instalacao = instalacao;
        this.origem = origem;
        this.pedido = pedido;
    }

    public boolean permitido() {
        var acesso = sessoes.buscar(pedido);
        return acesso != null && instalacao.administradorDaInstalacao(acesso.usuario());
    }

    @GetMapping("/afirma/agentes")
    String pagina(Model modelo, HttpServletResponse resposta) {
        resposta.setHeader("Cache-Control", "no-store");
        if (!permitido()) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        modelo.addAttribute("agentes", agentes.listar());
        return "paginas/agentes";
    }

    @PostMapping(value = "/afirma/agentes", consumes = "application/json")
    @ResponseBody
    Map<String, String> salvar(@RequestBody ServicoAgentes.Cadastro cadastro, HttpServletResponse resposta) {
        resposta.setHeader("Cache-Control", "no-store");
        if (!permitido() || !origem.aceita(pedido.getHeader("Origin")))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        try {
            agentes.salvar(cadastro);
            return Map.of("mensagem", "Cadastro salvo.");
        } catch (ResponseStatusException erro) {
            resposta.setStatus(erro.getStatusCode().value());
            return Map.of("mensagem", erro.getReason());
        }
    }
}
