package com.afirma.assina;

import jakarta.servlet.http.HttpServletRequest;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
class AcessoConviteAssineAi {
    private static final String COOKIE = "assineai_convite";
    private static final Duration CODIGO = Duration.ofMinutes(10);
    private static final Duration SESSAO = Duration.ofMinutes(30);
    private static final DefaultRedisScript<Long> VERIFICAR = new DefaultRedisScript<>("""
        local resumo = redis.call('GET', KEYS[1])
        if not resumo then return 0 end
        if resumo == ARGV[1] then
            redis.call('DEL', KEYS[1], KEYS[2])
            redis.call('SET', KEYS[3], ARGV[2], 'EX', ARGV[3])
            return 1
        end
        local tentativas = redis.call('INCR', KEYS[2])
        if tentativas == 1 then redis.call('EXPIRE', KEYS[2], 600) end
        if tentativas >= 5 then redis.call('DEL', KEYS[1]) end
        return 0
        """, Long.class);
    private static final DefaultRedisScript<Long> RESERVAR_ENVIO = new DefaultRedisScript<>("""
        if redis.call('EXISTS', KEYS[1]) == 1 then return 0 end
        if tonumber(redis.call('GET', KEYS[2]) or '0') >= 6 then return 0 end
        local enviados = redis.call('INCR', KEYS[2])
        if enviados == 1 then redis.call('EXPIRE', KEYS[2], 3600) end
        redis.call('SET', KEYS[1], '1', 'EX', 60)
        return 1
        """, Long.class);

    private final StringRedisTemplate redis;
    private final EnviadorCodigoConvite email;
    private final ConfiguracaoPasskey.OrigemPasskey origem;

    AcessoConviteAssineAi(StringRedisTemplate redis, EnviadorCodigoConvite email,
            ConfiguracaoPasskey.OrigemPasskey origem) {
        this.redis = redis;
        this.email = email;
        this.origem = origem;
    }

    boolean envioDisponivel() { return email.configurado(); }

    long segundosParaReenvio(UUID id) {
        Long segundos = redis.getExpire(chave(id, "intervalo"), TimeUnit.SECONDS);
        return segundos == null ? 0 : Math.max(0, segundos);
    }

    void enviar(UUID id, String token, String destinatario) {
        if (!envioDisponivel())
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "O envio por e-mail está indisponível.");
        if (!Long.valueOf(1).equals(redis.execute(RESERVAR_ENVIO,
                List.of(chave(id, "intervalo"), chave(id, "quantidade")))))
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Aguarde antes de pedir outro código.");
        String codigo = SegredosAssinatura.novoCodigo();
        email.enviarMensagem(destinatario, "Código para assinar na FIRMA",
                "Seu código de acesso é " + codigo + ". Ele vale por 10 minutos.");
        redis.delete(chave(id, "tentativas"));
        redis.opsForValue().set(chave(id, "codigo"), SegredosAssinatura.resumo(token + ":" + codigo), CODIGO);
    }

    ResponseCookie autenticar(UUID id, String token, String codigo) {
        if (codigo == null || !codigo.matches("[0-9]{8}")) throw codigoInvalido();
        String segredo = SegredosAssinatura.novoSegredo();
        String expira = Instant.now().plus(SESSAO).toString();
        Long valido = redis.execute(VERIFICAR, List.of(chave(id, "codigo"), chave(id, "tentativas"),
                    chave(id, "sessao:" + SegredosAssinatura.resumo(segredo))),
                SegredosAssinatura.resumo(token + ":" + codigo), expira, Long.toString(SESSAO.toSeconds()));
        if (!Long.valueOf(1).equals(valido)) throw codigoInvalido();
        return cookie(token, segredo, SESSAO);
    }

    String expira(UUID id, HttpServletRequest pedido) {
        String segredo = SessaoPasskey.lerCookie(pedido, COOKIE);
        return segredo == null ? null : redis.opsForValue().get(chave(id, "sessao:" + SegredosAssinatura.resumo(segredo)));
    }

    ResponseCookie sair(UUID id, String token, HttpServletRequest pedido) {
        String segredo = SessaoPasskey.lerCookie(pedido, COOKIE);
        if (segredo != null) redis.delete(chave(id, "sessao:" + SegredosAssinatura.resumo(segredo)));
        return cookie(token, "", Duration.ZERO);
    }

    private ResponseCookie cookie(String token, String valor, Duration duracao) {
        return ResponseCookie.from(COOKIE, valor).httpOnly(true).secure(origem.endereco().startsWith("https://"))
                .sameSite("Strict").path("/api/assineai-convites/" + token).maxAge(duracao).build();
    }

    private static String chave(UUID id, String sufixo) {
        return "assineai:convite:{" + id + "}:" + sufixo;
    }

    private static ResponseStatusException codigoInvalido() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, "Código inválido ou expirado. Confira o e-mail.");
    }
}
