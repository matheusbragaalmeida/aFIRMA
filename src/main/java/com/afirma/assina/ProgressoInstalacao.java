package com.afirma.assina;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import tools.jackson.databind.ObjectMapper;

@Component
final class ProgressoInstalacao implements WebMvcConfigurer, HandlerInterceptor {
    private static final String ATRIBUTO = ProgressoInstalacao.class.getName();
    private static final Duration PRAZO = Duration.ofHours(1);
    private final StringRedisTemplate redis;
    private final ObjectMapper json;

    ProgressoInstalacao(StringRedisTemplate redis, ObjectMapper json) {
        this.redis = redis;
        this.json = json;
    }

    record Evento(String operacao, int sequencia, long horario, String servico,
                  String etapa, String resultado, String mensagem) {}

    private record Diario(String chave, String id, List<Evento> eventos, ProgressoInstalacao dono) {}

    @Override
    public void addInterceptors(InterceptorRegistry registro) {
        registro.addInterceptor(this).addPathPatterns("/api/instalacao", "/api/instalacao/**");
    }

    // Capacidade aleatória da aba. Nunca vai na URL nem no corpo dos eventos.
    private String chave(HttpServletRequest pedido) {
        String segredo = pedido.getHeader("X-Guia");
        if (segredo == null || !segredo.matches("[a-f0-9]{64}"))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        return "guia:progresso:" + UUID.nameUUIDFromBytes(segredo.getBytes(java.nio.charset.StandardCharsets.US_ASCII));
    }

    String consultar(HttpServletRequest pedido) {
        String valor = redis.opsForValue().get(chave(pedido));
        return valor == null ? "[]" : valor;
    }

    void iniciar(HttpServletRequest pedido) {
        if (pedido.getHeader("X-Guia") == null) return;
        String chave = chave(pedido);
        if (!Boolean.TRUE.equals(redis.opsForValue().setIfAbsent(chave, "[]", PRAZO)))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Operação já recebida.");
        pedido.setAttribute(ATRIBUTO, new Diario(chave, UUID.randomUUID().toString(), new ArrayList<>(), this));
        emitir("firma", "inicio", "executando", "Solicitação recebida.");
    }

    static void etapa(String id, String etapa, String mensagem) {
        emitir(id, etapa, "executando", mensagem);
    }

    static void emitir(String id, String etapa, String resultado, String mensagem) {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes atributos
                && atributos.getRequest().getAttribute(ATRIBUTO) instanceof Diario diario) {
            diario.dono().registrar(diario, id, etapa, resultado, mensagem);
        }
    }

    private void registrar(Diario diario, String id, String etapa, String resultado, String mensagem) {
        var eventos = diario.eventos();
        eventos.add(new Evento(diario.id(), eventos.size() + 1, Instant.now().toEpochMilli(),
                id, etapa, resultado, mensagem));
        try {
            redis.opsForValue().set(diario.chave(), json.writeValueAsString(eventos), PRAZO);
        } catch (org.springframework.dao.DataAccessException ignorada) {
            // A próxima etapa republica o diário sem repetir a operação.
        }
    }

    @Override
    public void afterCompletion(HttpServletRequest pedido, HttpServletResponse resposta, Object handler, Exception erro) {
        if (!(pedido.getAttribute(ATRIBUTO) instanceof Diario diario)) return;
        boolean falhou = erro != null || resposta.getStatus() >= 400;
        boolean pendente = diario.eventos().stream().anyMatch(e -> e.resultado().equals("acao"));
        registrar(diario, falhou ? diario.eventos().getLast().servico() : "firma", "fim",
                falhou ? "falha" : pendente ? "acao" : "concluido",
                falhou ? "Operação não concluída. Confira o estado do serviço."
                        : pendente ? "Confira as pendências em Serviços." : "Solicitação concluída.");
    }
}
