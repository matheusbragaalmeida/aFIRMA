package com.afirma.assina;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

@Component
public class AcessoEngenharia {
    private final boolean ativa;
    private final SessaoPasskey sessoes;
    private final ServicoInstalacao instalacao;
    private final HttpServletRequest pedido;

    AcessoEngenharia(@Value("${APP_ENGENHARIA_ATIVA:false}") boolean ativa, Environment ambiente,
            SessaoPasskey sessoes, ServicoInstalacao instalacao, HttpServletRequest pedido) {
        this.ativa = ativa && ambiente.matchesProfiles("local-test");
        this.sessoes = sessoes;
        this.instalacao = instalacao;
        this.pedido = pedido;
    }

    public boolean permitido() {
        if (!ativa) return false;
        var acesso = sessoes.buscar(pedido);
        return acesso != null && instalacao.administradorDaInstalacao(acesso.usuario());
    }
}
