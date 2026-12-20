package com.afirma.assina;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.server.ResponseStatusException;

@Controller
class ControleEngenharia {
    private final AcessoEngenharia acesso;
    private final List<Item> itens;

    private final ExclusaoEngenharia arquivos;
    private final ConfiguracaoPasskey.OrigemPasskey origem;

    ControleEngenharia(AcessoEngenharia acesso, ExclusaoEngenharia arquivos, ConfiguracaoPasskey.OrigemPasskey origem) {
        this.arquivos = arquivos;
        this.origem = origem;
        this.acesso = acesso;
        this.itens = carregar();
    }

    @GetMapping("/afirma/engenharia")
    String pagina(HttpServletResponse resposta, Model modelo) {
        resposta.setHeader("Cache-Control", "no-store");
        if (!acesso.permitido()) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        modelo.addAttribute("itens", itens);
        try {
            var lista = arquivos.listar();
            modelo.addAttribute("arquivos", lista);
            if (lista.isEmpty()) modelo.addAttribute("aviso", "Nenhum teste ou migração encontrado nesta revisão.");
        } catch (IOException erro) {
            modelo.addAttribute("aviso", "Arquivos locais indisponíveis. Confira APP_ENGENHARIA_REPO.");
        }
        return "paginas/engenharia";
    }

    @PostMapping(value = "/afirma/engenharia/exclusao", consumes = "application/json")
    @ResponseBody
    ExclusaoEngenharia.Resultado excluir(@RequestHeader("Origin") String endereco,
            @RequestBody ExclusaoEngenharia.Pedido pedido, HttpServletResponse resposta) {
        resposta.setHeader("Cache-Control", "no-store");
        if (!acesso.permitido() || !origem.aceita(endereco)) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        try {
            return arquivos.processar(pedido);
        } catch (ResponseStatusException erro) {
            resposta.setStatus(erro.getStatusCode().value());
            return new ExclusaoEngenharia.Resultado(erro.getReason(), null, false);
        } catch (InterruptedException erro) {
            Thread.currentThread().interrupt();
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE);
        } catch (IOException erro) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE);
        }
    }

    private static List<Item> carregar() {
        try {
            var linhas = new ClassPathResource("engenharia.txt").getContentAsString(StandardCharsets.UTF_8);
            var dados = linhas.lines().filter(l -> !l.isBlank()).map(Item::ler).toList();
            if (dados.stream().map(Item::id).distinct().count() == dados.size()) return dados;
        } catch (IOException | IllegalArgumentException erro) {
            // Uma projeção inválida não deve impedir a abertura dos outros módulos.
        }
        return List.of();
    }

    record Item(String id, String categoria, String origem, String finalidade, String ambiente,
                String estado, String arquivo, String evidencia, String impacto, String recuperacao) {
        static Item ler(String linha) {
            var c = linha.split("[|]", -1);
            for (int i = 0; i < c.length; i++) c[i] = c[i].strip();
            if (c.length != 12 || !c[0].isEmpty() || !c[11].isEmpty()
                    || !c[1].matches("ENG-[0-9]+") || !c[3].matches("[1-9][0-9]*")
                    || !Set.of("Testes", "Banco", "Ambiente").contains(c[2])
                    || !Set.of("Cadastrado", "Execução observada", "Cobertura ausente", "Desatualizado").contains(c[6])
                    || !c[7].matches("[a-zA-Z0-9_-]+(/[a-zA-Z0-9_-]+)*[.][a-zA-Z0-9]+"))
                throw new IllegalArgumentException();
            for (int i = 1; i <= 10; i++) {
                if (c[i].isBlank() || (i != 7 && (c[i].contains("/") || c[i].contains("\\") || c[i].contains("@"))))
                    throw new IllegalArgumentException();
            }
            return new Item(c[1], c[2], "#" + c[3], c[4], c[5], c[6], c[7], c[8], c[9], c[10]);
        }
    }
}
