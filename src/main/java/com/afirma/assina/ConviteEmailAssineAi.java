package com.afirma.assina;

import java.net.URI;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

@Component
final class ConviteEmailAssineAi implements CanalConvite {
    private final EnviadorCodigoConvite email;
    private final String origem;

    ConviteEmailAssineAi(EnviadorCodigoConvite email, Environment ambiente) {
        this.email = email;
        // FiltroAcessoConvite valida a origem pública ao iniciar a aplicação.
        String valor = ambiente.getProperty("ASSINEAI_URL_PUBLICA", "").replaceFirst("/$", "");
        this.origem = permitida(valor, ambiente.matchesProfiles("local-test")) ? valor : "";
    }

    private static boolean permitida(String valor, boolean teste) {
        if (valor.isBlank()) return false;
        URI uri = URI.create(valor);
        if (uri.getHost() == null || uri.getUserInfo() != null || uri.getQuery() != null
                || uri.getFragment() != null || !uri.getPath().isEmpty()) return false;
        return "https".equalsIgnoreCase(uri.getScheme()) || (teste && "http".equalsIgnoreCase(uri.getScheme())
                && ("localhost".equalsIgnoreCase(uri.getHost()) || "127.0.0.1".equals(uri.getHost())));
    }

    public String impedimento() {
        if (origem.isBlank()) return "Configure a origem pública do AssineAi para enviar convites.";
        if (!email.configurado()) return "Configure o servidor de e-mail e o remetente para enviar convites.";
        return "";
    }

    // O retorno do SMTP indica aceite pelo servidor, sem comprovar recebimento na caixa postal.
    public void enviar(String destinatario, String chave) {
        if (!impedimento().isEmpty()) throw new IllegalStateException(impedimento());
        if (destinatario == null || !destinatario.matches("[^\\s,;<>@]+@[^\\s,;<>@]+[.][^\\s,;<>@]+")
                || chave == null || !chave.matches("[A-Za-z0-9_-]{43}")) {
            throw new IllegalArgumentException("Destinatário ou convite inválido.");
        }
        try {
            email.transmitir(destinatario, "AssineAi | Convite para assinar",
                "Você recebeu um convite para assinar. Abra o link e solicite o código de acesso.\n\n"
                + origem + "/assineai/convite/" + chave + "\n\nNão compartilhe este link nem o código.");
        } catch (org.springframework.mail.MailAuthenticationException erro) {
            throw new Recusa(false);
        } catch (org.springframework.mail.MailSendException erro) {
            for (Throwable causa = erro; causa != null; causa = causa.getCause()) {
                if (causa instanceof java.net.ConnectException || causa instanceof java.net.UnknownHostException)
                    throw new Recusa(true);
            }
            for (Exception falha : erro.getMessageExceptions()) {
                if (falha instanceof jakarta.mail.SendFailedException envio
                        && envio.getInvalidAddresses() != null && envio.getInvalidAddresses().length > 0)
                    throw new Recusa(false);
            }
            throw erro;
        }
    }
}
