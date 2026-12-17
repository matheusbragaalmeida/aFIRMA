package com.afirma.assina;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;

@EnabledIfEnvironmentVariable(named = "AFIRMA_GLOBAL_TEST_URL", matches = ".+")
class RdnBancoTest {
    @Test
    void novasAssinaturasFixamAPublicacaoEPreservamOHistoricoAnterior() throws Exception {
        var origem = new DriverManagerDataSource(System.getenv("AFIRMA_GLOBAL_TEST_URL"),
                "postgres", "senha-isolada-testes");
        var estrutura = new ResourceDatabasePopulator(new ClassPathResource("db/estrutura-global.sql"),
                new ClassPathResource("db/estrutura-assineai.sql"), new ClassPathResource("db/estrutura-rdn.sql"));
        estrutura.setSeparator("@@");
        estrutura.execute(origem);
        var banco = new JdbcTemplate(origem);
        var regras = new RegrasNegocio(banco);
        var json = new ObjectMapper();
        var arquivos = mock(ArmazenamentoMinio.class);
        when(arquivos.ativo()).thenReturn(true);
        when(arquivos.guardar(any(UUID.class), eq("original"), any(byte[].class)))
                .thenAnswer(chamada -> chamada.getArgument(0, UUID.class) + "/original");
        var preparacao = new ServicoPreparacaoAssineAi(banco, new ValidadorPedidoAssinatura(null),
                new ServicoCamposPdf(), arquivos, json, new HistoricoAssineAi(banco, json), regras);
        var pdf = new MockMultipartFile("pdfs", "teste.pdf", "application/pdf", ArquivosAssinaturaTeste.pdf());
        new TransactionTemplate(new DataSourceTransactionManager(origem)).executeWithoutResult(transacao -> {
            transacao.setRollbackOnly();
            int usuario = banco.queryForObject("""
                    INSERT INTO "GLOBAL" ("GlobalNomeUsuario", "GlobalSobrenomeUsuario", "GlobalEmailUsuario")
                    VALUES ('Ana', 'RDN', 'rdn-teste@example.test') RETURNING "GlobalId"
                    """, Integer.class);
            var acesso = new SessaoPasskey.Acesso(usuario, Instant.now().plusSeconds(300));
            var inicial = regras.listar().getFirst();
            assertEquals("+ Assinatura", inicial.nome());
            assertEquals(inicial, regras.listar().getFirst());
            var rascunho = regras.obter(inicial.id());
            String original = rascunho.bpmn();
            var anterior = criar(preparacao, pdf, acesso);
            assertNull(publicacao(banco, anterior));

            var primeira = regras.publicar(inicial.id(), rascunho.revisao(), usuario);
            assertEquals(primeira, regras.publicar(inicial.id(), rascunho.revisao(), usuario));
            var comPrimeira = criar(preparacao, pdf, acesso);
            String novoXml = original.replace("Preparar e criar envelope", "Preparar documento RDN");
            org.junit.jupiter.api.Assertions.assertNotEquals(original, novoXml);
            var editada = regras.salvar(inicial.id(), rascunho.revisao(), novoXml);
            assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class,
                    () -> regras.salvar(inicial.id(), rascunho.revisao(), novoXml)).getStatusCode());
            var segunda = regras.publicar(inicial.id(), editada.revisao(), usuario);
            var comSegunda = criar(preparacao, pdf, acesso);

            assertEquals(1, primeira.versao());
            assertEquals(2, segunda.versao());
            assertEquals(primeira.id(), publicacao(banco, comPrimeira));
            assertEquals(segunda.id(), publicacao(banco, comSegunda));
            assertEquals(original, bpmn(banco, anterior));
            assertEquals(original, bpmn(banco, comPrimeira));
            assertEquals(novoXml, bpmn(banco, comSegunda));
        });
    }

    private UUID criar(ServicoPreparacaoAssineAi preparacao, MockMultipartFile pdf, SessaoPasskey.Acesso acesso) {
        var campo = new ServicoEnvelopes.CampoNovo(CampoAssinatura.Tipo.ASSINATURA, 1, .1, .1, .2, .1, 0);
        var signatario = new ServicoEnvelopes.SignatarioNovo("Ana", "signataria@example.test", null, null, null,
                null, List.of(campo), List.of("tela"), List.of(), null, null, null);
        var pedido = new ServicoLoteAssinatura.Pedido("aFIRMA", "Assinatura RDN", List.of(signatario),
                List.of(new ServicoLoteAssinatura.DocumentoNovo("Documento teste")), null, null, UUID.randomUUID());
        return org.junit.jupiter.api.Assertions.assertDoesNotThrow(
                () -> preparacao.criar(pedido, List.of(pdf), List.of(SegredosAssinatura.novoSegredo()), acesso).identificador());
    }

    private UUID publicacao(JdbcTemplate banco, UUID assinatura) {
        return banco.queryForObject("""
                SELECT "AssineAiRegraPublicacaoId" FROM "AssineAi" WHERE "AssineAiId" = ?
                """, UUID.class, assinatura);
    }

    private String bpmn(JdbcTemplate banco, UUID assinatura) {
        return banco.queryForObject("""
                SELECT "HistoricoDados"->>'bpmn' FROM "AssineAiHistoricos"
                 WHERE "AssineAiId" = ? AND "HistoricoAcao" = 'ASSINATURA_CRIADA'
                """, String.class, assinatura);
    }
}
