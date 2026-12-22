package com.afirma.assina;

import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.support.TransactionTemplate;

// Apenas para a base local descartável descrita em MANUTENCAO.md.
public class VerificarPrimeiroAdministrador {
    private static final class Contas extends ContasServicosInstalacao {
        int chamadas;

        Contas() {
            super("", "", "", "", "", "", null);
        }

        @Override
        Resultado criar(String servico, ServicoInstalacao.Cadastro cadastro, String senha) {
            if (++chamadas == 1) return new Resultado("BLOQUEADO", null, "Interrupção simulada");
            return new Resultado("PRONTO", servico, null);
        }
    }

    private static void conferir(boolean condicao, String motivo) {
        if (!condicao) throw new AssertionError(motivo);
    }

    public static void main(String[] args) {
        int porta = Integer.parseInt(System.getenv("ENSAIO_PORTA"));
        var fonte = new DriverManagerDataSource("jdbc:postgresql://127.0.0.1:" + porta + "/ensaio_293",
                "postgres", System.getenv("ENSAIO_SENHA"));
        var banco = new JdbcTemplate(fonte);
        var transacao = new TransactionTemplate(new DataSourceTransactionManager(fonte));
        var acesso = new AcessoGlobal(banco);
        var contas = new Contas();
        var guia = new ServicoInstalacao(banco, transacao, contas, null, null, acesso,
                new WhatsappInstalacao(null, ""), new N8nInstalacao(false, null), null);
        var pedido = new ServicoInstalacao.Pedido("Ana", "Teste", "ana@example.invalid", "anateste",
                UUID.randomUUID().toString(), true, false, null, null, null, null);
        conferir(guia.situacao().cadastro() == null, "Use uma base descartável vazia");
        var parcial = guia.executar(pedido);
        conferir(parcial.cadastro() != null && !parcial.servicosProntos(), "Falha não preservou o cadastro");
        String consulta = "SELECT \"GlobalId\" FROM \"GLOBAL\"";
        int id = banco.queryForObject(consulta, Integer.class);
        var retomada = guia.executar(pedido);
        conferir(retomada.servicosProntos() && !retomada.concluida(), "Falta a primeira passkey");
        conferir(parcial.cadastro().equals(retomada.cadastro()) && contas.chamadas == 5,
                "A retomada alterou o cadastro ou repetiu um serviço pronto");
        var cfg = new ConfiguracaoPasskey();
        var origem = new ConfiguracaoPasskey.OrigemPasskey("http://localhost:8081", "localhost");
        var cadastro = new CadastroPasskey(banco, cfg.operacoesPasskey(banco, origem), transacao, acesso);
        conferir(!cadastro.opcoes(guia.prepararPasskey()).isBlank(), "Sem opções para a primeira passkey");
        conferir(banco.queryForObject(consulta, Integer.class) == id, "Administrador substituído");
        System.out.println("Cadastro único, retomada e preparação da primeira passkey conferidos.");
    }
}
