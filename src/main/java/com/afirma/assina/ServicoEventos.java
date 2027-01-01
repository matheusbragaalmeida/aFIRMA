package com.afirma.assina;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.TransactionException;

@Service
final class ServicoEventos {
    enum Origem { COMPONENTE, TELA, SERVICO, PERSISTENCIA, PRESENCA, MOTOR }
    enum Falha { SINALIZAR_LACUNA, ENFILEIRAR, BLOQUEAR }
    enum Resultado { REGISTRADO, REPETIDO, LACUNA, PENDENTE }
    enum Captura { INTEGRAL, MASCARADO, RESUMO_INTEGRIDADE, SOMENTE_OCORRENCIA, DESATIVADA }
    record Contexto(UUID evento, UUID instancia, String elemento, UUID ocorrencia, UUID comando,
                    UUID causa, Origem origem, String origemId, String tipo, Instant ocorridoEm,
                    String atorTipo, String atorId, Integer globalId, String objetoTipo, String objetoId,
                    UUID historico) {
        Contexto {
            Objects.requireNonNull(evento);
            Objects.requireNonNull(instancia);
            Objects.requireNonNull(ocorrencia);
            Objects.requireNonNull(origem);
            Objects.requireNonNull(ocorridoEm);
            if (evento.equals(causa) || tipo == null || !tipo.matches("[A-Z][A-Z0-9_]{0,99}")
                    || origemId == null || origemId.isBlank() || atorTipo == null || atorTipo.isBlank()
                    || "ServicoEventos".equalsIgnoreCase(origemId))
                throw new IllegalArgumentException("Identificação do evento inválida.");
        }
    }
    record Protegido(Contexto contexto, Falha falha, Map<String,String> dados, Map<String,Captura> politicas) {}

    private final RepositorioEventos repositorio;

    ServicoEventos(RepositorioEventos repositorio) {
        this.repositorio = repositorio;
    }

    // Somente campos de negócio declarados podem atravessar a fronteira da origem.
    enum Campo { TITULO, ESTADO, NOME, CPF, DOCUMENTO, VALOR, DESCRICAO }

    static Protegido proteger(Contexto contexto, Falha falha, Map<Campo,Captura> politica, Map<Campo,String> valores) {
        var dados = new LinkedHashMap<String,String>();
        var aplicadas = new LinkedHashMap<String,Captura>();
        politica.forEach((campo, modo) -> {
            if (modo == Captura.DESATIVADA || !valores.containsKey(campo)) return;
            aplicadas.put(campo.name(), modo);
            if (modo == Captura.SOMENTE_OCORRENCIA) return;
            String valor = Objects.requireNonNull(valores.get(campo));
            dados.put(campo.name(), switch (modo) {
                case INTEGRAL -> valor;
                case MASCARADO -> "***";
                case RESUMO_INTEGRIDADE -> resumo(valor);
                default -> throw new IllegalArgumentException("Captura inválida.");
            });
        });
        return new Protegido(contexto, Objects.requireNonNull(falha), Map.copyOf(dados), Map.copyOf(aplicadas));
    }

    private static String resumo(String valor) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(valor.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException erro) {
            throw new IllegalStateException(erro);
        }
    }

    Resultado registrar(Contexto contexto, Falha falha, Map<Campo,Captura> politica, Map<Campo,String> valores) {
        var evento = proteger(contexto, falha, politica, valores);
        try {
            return repositorio.gravar(evento);
        } catch (DataIntegrityViolationException | org.springframework.dao.IncorrectResultSizeDataAccessException invalido) {
            throw invalido;
        } catch (DataAccessException | TransactionException indisponivel) {
            return switch (falha) {
                case BLOQUEAR -> throw new IllegalStateException("Evidência obrigatória indisponível.", indisponivel);
                case SINALIZAR_LACUNA -> {
                    System.getLogger(ServicoEventos.class.getName()).log(System.Logger.Level.WARNING,
                            "Lacuna no histórico da instância {0}, evento {1}", contexto.instancia(), contexto.evento());
                    yield Resultado.LACUNA;
                }
                case ENFILEIRAR -> {
                    repositorio.enfileirar(evento);
                    yield Resultado.PENDENTE;
                }
            };
        }
    }

    void assinatura(UUID id, UUID assinatura, UUID signatario, String acao, Instant instante,
                    String estado, boolean autorRegistrado) {
        boolean participante = !autorRegistrado && signatario != null && switch (acao) {
            case "CONVITE_ABERTO", "ASSINATURA_REGISTRADA", "ASSINATURA_RECUSADA" -> true;
            default -> false;
        };
        String atorTipo = autorRegistrado ? "HISTORICO" : participante ? "SIGNATARIO" : "SISTEMA";
        String atorId = autorRegistrado ? id.toString() : participante ? signatario.toString() : "AssineAi";
        for (UUID instancia : repositorio.instancias(assinatura)) {
            var contexto = new Contexto(id, instancia, null, id, null, null, Origem.PERSISTENCIA,
                    "AssineAiHistoricos", acao, instante, atorTipo, atorId, null, "AssineAi", assinatura.toString(), id);
            registrar(contexto, Falha.ENFILEIRAR, Map.of(Campo.ESTADO, Captura.INTEGRAL),
                    estado == null ? Map.of() : Map.of(Campo.ESTADO, estado));
        }
    }

    void comando(UUID instancia, UUID comando, String etapa, UUID pessoa, UUID envelope) {
        registrar(new Contexto(comando, instancia, etapa, comando, comando, null, Origem.SERVICO,
                "TransicoesOperaton", "COMANDO_PREPARADO", Instant.now(),
                pessoa == null ? "SERVICO" : "SIGNATARIO", pessoa == null ? "AssineAi" : pessoa.toString(),
                null, "AssineAi", envelope.toString(), null), Falha.BLOQUEAR, Map.of(), Map.of());
    }

    void inicio(UUID instancia, UUID comando) {
        registrar(new Contexto(comando, instancia, "inicio", comando, comando, null, Origem.MOTOR, "Operaton",
                "INSTANCIA_INICIADA", Instant.now(), "SISTEMA", "Operaton", null, null, null, null),
                Falha.ENFILEIRAR, Map.of(), Map.of());
    }
}
