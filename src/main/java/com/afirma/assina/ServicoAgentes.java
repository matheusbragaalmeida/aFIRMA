package com.afirma.assina;

import java.math.BigDecimal;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
class ServicoAgentes {
    record Cadastro(Long id, String nome, String instrucoes, String provedor, String modelo,
                    BigDecimal temperatura, boolean chat, boolean whatsapp, String estado, Long versao) {}

    private final JdbcTemplate banco;
    private final ServicoInstalacao instalacao;
    private final DestinosInstalacao destinos;

    ServicoAgentes(JdbcTemplate banco, ServicoInstalacao instalacao, DestinosInstalacao destinos) {
        this.banco = banco;
        this.instalacao = instalacao;
        this.destinos = destinos;
    }

    List<Cadastro> listar() {
        return banco.query("""
            SELECT "AgenteId", "AgenteNome", "AgenteInstrucoes", "AgenteProvedor", "AgenteModelo",
                   "AgenteTemperatura", "AgenteChat", "AgenteWhatsApp", "AgenteEstado", "AgenteVersao"
            FROM "Agente" ORDER BY "AgenteNome", "AgenteId"
            """, (r, i) -> new Cadastro(r.getLong(1), r.getString(2), r.getString(3), r.getString(4),
                r.getString(5), r.getBigDecimal(6), r.getBoolean(7), r.getBoolean(8), r.getString(9), r.getLong(10)));
    }

    private static void exigir(boolean ok, String mensagem) {
        if (!ok) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, mensagem);
    }

    private static String texto(String valor, int limite) {
        String limpo = valor == null ? "" : valor.strip();
        exigir(limpo.length() <= limite && limpo.indexOf(0) < 0, "Confira o conteúdo e o tamanho dos campos.");
        return limpo;
    }

    private void verificarN8n() {
        var etapa = instalacao.situacao().etapas().stream()
            .filter(e -> "n8n".equals(e.servico()) && "PRONTO".equals(e.estado())).findFirst()
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "Conclua a configuração do n8n antes de ativar."));
        if (etapa.origem() == null) {
            boolean local = "LOCAL".equals(etapa.identificador());
            instalacao.testarN8n(new N8nInstalacao.Escolha(local ? "LOCAL" : "EXTERNO", etapa.identificador(), true));
        } else {
            destinos.testar(new DestinosInstalacao.Escolha("n8n", etapa.origem(), etapa.identificador(), true));
        }
    }

    void salvar(Cadastro item) {
        var nome = texto(item.nome(), 100);
        var instrucoes = texto(item.instrucoes(), 20000);
        var provedor = texto(item.provedor(), 80);
        var modelo = texto(item.modelo(), 120);
        var t = item.temperatura();
        exigir(!nome.isBlank(), "Informe o nome.");
        exigir(t == null || t.signum() >= 0 && t.compareTo(BigDecimal.valueOf(2)) <= 0
            && t.stripTrailingZeros().scale() <= 2, "Use temperatura de 0 a 2 com até duas casas decimais.");
        boolean pausa = "PAUSADO".equals(item.estado());
        boolean ativo = "ATIVO".equals(item.estado());
        exigir(ativo || pausa || "RASCUNHO".equals(item.estado()), "Estado inválido.");
        exigir((item.id() == null) == (item.versao() == null), "Confira a versão do cadastro.");
        exigir(!pausa || item.id() != null, "Ative o agente antes de pausar.");
        if (ativo) {
            exigir(!instrucoes.isBlank() && !provedor.isBlank() && !modelo.isBlank() && t != null
                && (item.chat() || item.whatsapp()), "Preencha todos os campos e escolha pelo menos um canal.");
            verificarN8n();
        }
        if (item.id() == null) {
            banco.update("""
                INSERT INTO "Agente" ("AgenteNome","AgenteInstrucoes","AgenteProvedor","AgenteModelo",
                    "AgenteTemperatura","AgenteChat","AgenteWhatsApp","AgenteEstado") VALUES (?,?,?,?,?,?,?,?)
                """, nome, instrucoes, provedor, modelo, t, item.chat(), item.whatsapp(), item.estado());
            return;
        }
        int linhas = banco.update("""
            UPDATE "Agente" SET "AgenteNome"=?, "AgenteInstrucoes"=?, "AgenteProvedor"=?, "AgenteModelo"=?,
                "AgenteTemperatura"=?, "AgenteChat"=?, "AgenteWhatsApp"=?, "AgenteEstado"=?, "AgenteVersao"="AgenteVersao"+1
            WHERE "AgenteId"=? AND "AgenteVersao"=? AND (? <> 'PAUSADO' OR "AgenteEstado"='ATIVO')
            """, nome, instrucoes, provedor, modelo, t, item.chat(), item.whatsapp(), item.estado(),
            item.id(), item.versao(), item.estado());
        if (linhas != 1) throw new ResponseStatusException(HttpStatus.CONFLICT, "Cadastro alterado. Recarregue a grade antes de editar.");
    }
}
