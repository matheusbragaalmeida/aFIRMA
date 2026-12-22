package com.afirma.assina;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.ObjectMapper;

public class VerificarFilaConvites {
    static final String EMAIL = "ana@example.invalid";
    static final String CHAVE = SegredosAssinatura.novoSegredo();
    static final UUID ID = UUID.randomUUID(), PESSOA = UUID.randomUUID();
    static class Caixa implements CanalConvite {
        final AtomicInteger chamadas = new AtomicInteger();
        String modo = "ok";
        public String impedimento() { return ""; }
        public void enviar(String email, String chave) {
            assert EMAIL.equals(email) && CHAVE.equals(chave);
            chamadas.incrementAndGet();
            if (modo.equals("recusa")) throw new Recusa(true);
            if (modo.equals("incerta")) throw new IllegalStateException();
        }
    }
    static final DriverManagerDataSource fonte = new DriverManagerDataSource("jdbc:postgresql://127.0.0.1/qa292", "postgres", "");
    static final JdbcTemplate banco = new JdbcTemplate(fonte);
    static final TransactionTemplate tx = new TransactionTemplate(new DataSourceTransactionManager(fonte));
    static void estado(String valor) {
        assert valor.equals(banco.queryForObject("""
            SELECT "EntregaEstado" FROM "AssineAiEntregas" WHERE "SignatarioId"=?
            """, String.class, PESSOA)) : valor;
    }
    static void vencer() {
        banco.update("""
            UPDATE "AssineAiEntregas" SET "EntregaReservaAte"=now()-interval '1 minute',
                "EntregaProximaTentativaEm"=now()-interval '1 minute' WHERE "SignatarioId"=?
            """, PESSOA);
    }
    static void novo(FilaConvites fila) {
        tx.executeWithoutResult(s -> {
            banco.update("DELETE FROM \"AssineAiEntregas\" WHERE \"SignatarioId\"=?", PESSOA);
            fila.solicitar(ID, PESSOA, EMAIL, CHAVE);
        });
    }
    public static void main(String[] args) throws Exception {
        if (!VerificarFilaConvites.class.desiredAssertionStatus()) throw new IllegalStateException("Use -ea");
        var env = new StandardEnvironment();
        env.setActiveProfiles("local-test");
        var segredos = new SegredosAssinatura(env);
        var json = new ObjectMapper();
        var caixa = new Caixa();
        var repo = new RepositorioEntregas(banco, new HistoricoAssineAi(banco, json)) {
            @Override Item reservar() { return tx.execute(s -> super.reservar()); }
        };
        var protecao = new ServicoPedidosAssinatura(banco, segredos, json);
        var fila = new FilaConvites(repo, protecao, segredos, Optional.of(caixa));
        assert banco.queryForObject("SELECT count(*) FROM \"AssineAi\"", Integer.class)==0;
        banco.update("""
            INSERT INTO "AssineAi" ("AssineAiId","AssineAiNomeEmpresa","AssineAiNomeDocumento",
                "AssineAiCriador","AssineAiCriadaEm","AssineAiExpiraEm") VALUES (?,'QA','QA','QA',now(),now()+interval '1 day')
            """, ID);
        banco.update("""
            INSERT INTO "AssineAiSignatarios" ("SignatarioId","AssineAiId","SignatarioNome","SignatarioEmail",
                "SignatarioFormasNotificacao","SignatarioResumoConvite","SignatarioConviteExpiraEm","SignatarioStatus",
                "SignatarioCriadoEm") VALUES (?,?,'Ana',?,ARRAY['email'],?,now()+interval '1 day','PENDENTE',now())
            """, PESSOA, ID, EMAIL, SegredosAssinatura.resumo(CHAVE));
        tx.executeWithoutResult(s -> { fila.solicitar(ID,PESSOA,EMAIL,CHAVE); s.setRollbackOnly(); });
        assert !fila.processar();
        novo(fila);
        var reserva = repo.reservar();
        assert reserva != null && !fila.processar();
        vencer();
        var retomada = new FilaConvites(repo, protecao, segredos, Optional.of(caixa));
        try (var pool = Executors.newFixedThreadPool(2)) {
            var a = pool.submit(retomada::processar);
            var b = pool.submit(fila::processar);
            assert a.get() != b.get();
        }
        estado("ACEITA");
        assert caixa.chamadas.get()==1;
        assert !repo.iniciar(reserva, SegredosAssinatura.resumo(CHAVE));
        assert !fila.processar();
        novo(fila);
        assert repo.iniciar(repo.reservar(), SegredosAssinatura.resumo(CHAVE));
        vencer();
        assert !retomada.processar();
        estado("INCERTA");
        assert caixa.chamadas.get()==1;
        novo(fila);
        caixa.modo="recusa";
        assert fila.processar() && !fila.processar();
        estado("PENDENTE");
        vencer();
        assert fila.processar();
        vencer();
        assert fila.processar() && !fila.processar();
        estado("FALHOU");
        novo(fila);
        caixa.modo="incerta";
        assert fila.processar() && !fila.processar();
        estado("INCERTA");
        novo(fila);
        banco.update("UPDATE \"AssineAiSignatarios\" SET \"SignatarioUltimoAcessoEm\"=now() WHERE \"SignatarioId\"=?",PESSOA);
        assert !fila.processar();
        estado("CANCELADA");
        assert caixa.chamadas.get()==5;
        assert banco.queryForObject("""
            SELECT count(*) FROM "AssineAiHistoricos" h WHERE strpos(row_to_json(h)::text,?)>0
            """, Integer.class, CHAVE)==0;
        assert banco.queryForObject("SELECT count(\"EntregaConviteCifrado\") FROM \"AssineAiEntregas\"", Integer.class)==0;
        System.out.println("OK: reversão, retomada, concorrência, recusa, incerteza, acesso e histórico");
    }
}
