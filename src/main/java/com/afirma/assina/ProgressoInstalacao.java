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
    private static final String MOTIVO = "instalacao.motivo";

    static void informarFalha(String mensagem) {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes atributos
                && atributos.getRequest().getAttribute(ATRIBUTO) instanceof Diario)
            atributos.getRequest().setAttribute(MOTIVO, mensagem);
    }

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
        String chave = chave(pedido);
        if (!Boolean.TRUE.equals(redis.opsForValue().setIfAbsent(chave, "[]", PRAZO)))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Operação já recebida.");
        pedido.setAttribute(ATRIBUTO, new Diario(chave, UUID.randomUUID().toString(), new ArrayList<>(), this));
        emitir("firma", "inicio", "executando", "Solicitação recebida.");
        if (pedido.getRequestURI().equals("/api/instalacao") && pedido.getParameter("canais") == null)
            registrarInicio((Diario) pedido.getAttribute(ATRIBUTO));
    }

    private void registrarInicio(Diario diario) {
        String arquivo = System.getenv("AFIRMA_LOG_INICIO");
        if (arquivo == null || arquivo.isBlank()) return;
        try (var linhas = java.nio.file.Files.lines(java.nio.file.Path.of(arquivo))) {
            linhas.limit(120).filter(l -> l.matches("[0-9]{13} .{1,220}")).forEach(l -> {
                var lista = diario.eventos();
                lista.add(new Evento(diario.id(), lista.size() + 1, Long.parseLong(l.substring(0, 13)),
                        "firma", "comando", "executando", "Inicialização · " + l.substring(14)));
            });
        } catch (java.io.IOException | java.io.UncheckedIOException erro) {
            detalhe("Registro da inicialização indisponível.");
        }
    }

    static final okhttp3.Interceptor HTTP = cadeia -> {
                    var pedido = cadeia.request();
                    long inicio = ProgressoInstalacao.iniciarHttp(pedido.method(), pedido.url().encodedPath());
                    try {
                        var resposta = cadeia.proceed(pedido);
                        ProgressoInstalacao.respostaHttp(inicio, "HTTP " + resposta.code());
                        return resposta;
                    } catch (java.io.IOException erro) {
                        ProgressoInstalacao.respostaHttp(inicio, erro.getClass().getSimpleName());
                        throw erro;
                    }
                };

    // Só caminhos fixos do instalador. Nunca registrar destino, parâmetros, cabeçalhos ou corpo.
    static long iniciarHttp(String metodo, String caminho) {
        String rota = switch (caminho) {
            case "/engine-rest/process-definition", "/sign_in", "/api", "/auth/login/", "/healthz/readiness", "/livez", "/", "/playground", "/installation/onboarding", "/api/rpc/v0/", "/auth/sign_out",
                 "/auth/sign_in", "/rest/login", "/rest/settings", "/rest/owner/setup", "/healthz",
                 "/login", "/setup", "/users/sign_in", "/api/v1/profile", "/engine-rest/engine",
                 "/api/v1/info", "/health", "/api/v1/health", "/settings" -> caminho;
            default -> caminho.matches("/sessoes/[a-f0-9-]{36}/(chatwoot|conexao|estado)")
                    ? "/sessoes/…/" + caminho.substring(caminho.lastIndexOf('/') + 1)
                    : caminho.matches("/api/v1/accounts/[0-9]+/(inboxes|inbox_members)")
                    ? "/api/v1/accounts/…/" + caminho.substring(caminho.lastIndexOf('/') + 1)
                    : "[rota protegida]";
        };
        detalhe("→ " + metodo + " " + rota);
        return System.nanoTime();
    }

    static void respostaHttp(long inicio, String resultado) {
        detalhe("← " + resultado + " · " + (System.nanoTime() - inicio) / 1_000_000 + " ms");
    }

    private static void detalhe(String texto) {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes atributos
                && atributos.getRequest().getAttribute(ATRIBUTO) instanceof Diario diario)
            emitir(diario.eventos().getLast().servico(), "comando", "executando", texto);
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
        var pendencias = diario.eventos().stream().filter(e -> e.resultado().equals("acao")).toList();
        String servico = falhou ? diario.eventos().getLast().servico() : "firma";
        String motivo = pedido.getAttribute(MOTIVO) instanceof String texto && !texto.isBlank()
                ? texto : "HTTP " + resposta.getStatus() + ". Confira o acesso e a disponibilidade do serviço.";
        if (!falhou && !pendencias.isEmpty()) {
            servico = pendencias.getFirst().servico();
            motivo = pendencias.getFirst().mensagem();
            if (pendencias.size() > 1) motivo += " Há " + pendencias.size() + " pendências em Serviços.";
        }
        registrar(diario, servico, "fim", falhou ? "falha" : !pendencias.isEmpty() ? "acao" : "concluido",
                falhou || !pendencias.isEmpty() ? motivo : "Solicitação concluída.");
    }
}
