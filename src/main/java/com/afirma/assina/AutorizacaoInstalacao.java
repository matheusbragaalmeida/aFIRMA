package com.afirma.assina;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Duration;
import java.util.List;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Component
final class AutorizacaoInstalacao implements WebMvcConfigurer, HandlerInterceptor {
    private static final String PRAZO = "instalacao.ate";
    private static final String PERFIL = "instalacao.perfil";
    private static final String OPERACAO = "instalacao.operacao";
    private static final DefaultRedisScript<Long> CONTADOR = new DefaultRedisScript<>("""
            local n = redis.call('INCR', KEYS[1])
            if n == 1 then redis.call('EXPIRE', KEYS[1], 60) end
            return n
            """, Long.class);

    private enum Grupo {
        PAGINA(0), CONSULTA(240), CONTA(10), CRITICA(3), PASSKEY(10), CONEXAO(30);
        final int limite;
        Grupo(int limite) { this.limite = limite; }
    }

    private final AcessoInstalacaoLocal local;
    private final ConfiguracaoPasskey.OrigemPasskey origem;
    private final ServicoInstalacao instalacao;
    private final SessaoPasskey sessoes;
    private final StringRedisTemplate redis;
    private final ProgressoInstalacao progresso;

    AutorizacaoInstalacao(AcessoInstalacaoLocal local, ConfiguracaoPasskey.OrigemPasskey origem,
            ServicoInstalacao instalacao, SessaoPasskey sessoes, StringRedisTemplate redis,
            ProgressoInstalacao progresso) {
        this.local = local;
        this.origem = origem;
        this.instalacao = instalacao;
        this.sessoes = sessoes;
        this.redis = redis;
        this.progresso = progresso;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registro) {
        registro.addInterceptor(this).addPathPatterns("/instalacao", "/api/instalacao", "/api/instalacao/**");
    }

    private Grupo grupo(String acao, HttpServletRequest pedido) {
        return switch (acao) {
            case "pagina" -> Grupo.PAGINA;
            case "estado", "progresso", "prontidao" -> Grupo.CONSULTA;
            case "reiniciar" -> "estado".equals(pedido.getParameter("acao")) ? Grupo.CONSULTA : Grupo.CRITICA;
            case "reiniciarChatwoot", "operarLocal" -> Grupo.CRITICA;
            case "opcoesPasskey", "cadastrarPasskey" -> Grupo.PASSKEY;
            case "testarN8n" -> Grupo.CONEXAO;
            case "testarDestino" -> "n8n".equals(pedido.getParameter("salvar")) ? Grupo.CONTA : Grupo.CONEXAO;
            case "whatsapp" -> pedido.getParameter("consulta") != null ? Grupo.CONSULTA : Grupo.CONTA;
            case "executar", "vincular", "vincularChatwoot", "confirmarDestino", "testarSms" -> Grupo.CONTA;
            default -> throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        };
    }

    @Override
    public boolean preHandle(HttpServletRequest pedido, HttpServletResponse resposta, Object handler) {
        resposta.setHeader("Cache-Control", "no-store");
        try {
            if (!(handler instanceof HandlerMethod metodo) || metodo.getBeanType() != ControleInstalacao.class)
                throw new ResponseStatusException(HttpStatus.FORBIDDEN);
            String acao = metodo.getMethod().getName();
            var grupo = grupo(acao, pedido);
            pedido.setAttribute(OPERACAO, grupo + "." + acao);
            if (!local.permitido(pedido) || (grupo != Grupo.PAGINA && !origem.aceita(pedido.getHeader("Origin"))))
                throw new ResponseStatusException(HttpStatus.FORBIDDEN);
            if (instalacao.exigeAcessoAdministrativo()) {
                var acesso = sessoes.buscar(pedido);
                if (acesso == null && grupo == Grupo.PAGINA) {
                    resposta.setStatus(HttpStatus.SEE_OTHER.value());
                    resposta.setHeader("Location", "/entrar");
                    registrar(pedido, resposta.getStatus());
                    return false;
                }
                if (acesso == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
                if (!instalacao.administradorDaInstalacao(acesso.usuario()) || grupo == Grupo.PASSKEY)
                    throw new ResponseStatusException(HttpStatus.FORBIDDEN);
                pedido.setAttribute(PERFIL, "administrador");
            } else {
                if (grupo == Grupo.PAGINA) {
                    pedido.getSession().setAttribute(PRAZO, System.currentTimeMillis() + Duration.ofMinutes(30).toMillis());
                } else {
                    var sessao = pedido.getSession(false);
                    if (sessao == null || !(sessao.getAttribute(PRAZO) instanceof Long ate) || ate <= System.currentTimeMillis())
                        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Reabra o guia de instalação.");
                }
                pedido.setAttribute(PERFIL, "inicial");
            }
            if (grupo == Grupo.PAGINA) return true;
            Long tentativas = redis.execute(CONTADOR, List.of("guia:limite:" + grupo));
            if (tentativas == null) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE);
            if (tentativas > grupo.limite) {
                resposta.setHeader("Retry-After", "60");
                throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Aguarde um minuto e tente novamente.");
            }
            if (grupo != Grupo.CONSULTA) progresso.iniciar(pedido);
            return true;
        } catch (ResponseStatusException erro) {
            registrar(pedido, erro.getStatusCode().value());
            throw erro;
        } catch (org.springframework.dao.DataAccessException erro) {
            registrar(pedido, 503);
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE);
        }
    }

    @Override
    public void afterCompletion(HttpServletRequest pedido, HttpServletResponse resposta, Object handler, Exception erro) {
        registrar(pedido, erro == null ? resposta.getStatus() : 500);
    }

    private static void registrar(HttpServletRequest pedido, int resultado) {
        LoggerFactory.getLogger(AutorizacaoInstalacao.class).info("guia operacao={} perfil={} status={}",
                pedido.getAttribute(OPERACAO), pedido.getAttribute(PERFIL) == null ? "negado" : pedido.getAttribute(PERFIL),
                resultado);
    }
}
