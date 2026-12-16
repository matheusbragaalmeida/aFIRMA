package com.afirma.assina;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Controller
class ControleTratorGlobal {
    private final SessaoPasskey sessoes;
    private final JdbcTemplate banco;

    private final CofreCertificadoEmpresa cofre;
    private final ConfiguracaoPasskey.OrigemPasskey origem;

    ControleTratorGlobal(SessaoPasskey sessoes, JdbcTemplate banco, CofreCertificadoEmpresa cofre,
            ConfiguracaoPasskey.OrigemPasskey origem) {
        this.sessoes = sessoes;
        this.banco = banco;
        this.cofre = cofre;
        this.origem = origem;
    }

    @GetMapping("/afirma/trator")
    String pagina(HttpServletRequest pedido, HttpServletResponse resposta, Model modelo) {
        resposta.setHeader("Cache-Control", "no-store");
        var acesso = sessoes.buscar(pedido);
        if (acesso == null) return "redirect:/entrar";

        var registros = banco.query("""
            SELECT "GlobalId", "GlobalNomeUsuario", "GlobalSobrenomeUsuario", "GlobalEmailUsuario", "GlobalUsuarioLogin"
            FROM "GLOBAL" WHERE "GlobalId"=?
            """, (linha, indice) -> new Registro(linha.getInt(1), linha.getString(2), linha.getString(3),
                linha.getString(4), linha.getString(5)), acesso.usuario());
        modelo.addAttribute("registros", registros);
        return "paginas/global/trator";
    }

    @GetMapping("/api/global/certificado")
    ResponseEntity<CofreCertificadoEmpresa.DadosCertificadoGlobal> certificado(
            HttpServletRequest pedido, HttpServletResponse resposta) {
        resposta.setHeader("Cache-Control", "no-store");
        int usuario = usuario(pedido);
        try {
            return cofre.consultarGlobal(usuario).map(ResponseEntity::ok)
                    .orElseGet(() -> ResponseEntity.noContent().build());
        } catch (ErroAssinatura erro) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, erro.getMessage());
        }
    }

    @ResponseBody
    @Transactional
    @PostMapping(path = "/api/global/cadastro", consumes = "multipart/form-data")
    public Cadastro atualizarCadastro(HttpServletRequest pedido, HttpServletResponse resposta,
            @RequestParam String nome, @RequestParam String sobrenome, @RequestParam String email,
            @RequestParam(required = false) MultipartFile certificado, @RequestParam(required = false) String senha,
            @RequestParam(required = false) Boolean permitirVencido) {
        resposta.setHeader("Cache-Control", "no-store");
        int usuario = usuario(pedido);
        if (!origem.aceita(pedido.getHeader("Origin"))) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        nome = validarCampo(nome, 50, "nome");
        sobrenome = validarCampo(sobrenome, 50, "sobrenome");
        email = validarCampo(email, 200, "e-mail");
        if (!emailValido(email)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Informe um e-mail válido");
        }
        try {
            banco.update("""
                    UPDATE "GLOBAL" SET "GlobalNomeUsuario"=?, "GlobalSobrenomeUsuario"=?, "GlobalEmailUsuario"=?
                    WHERE "GlobalId"=?
                    """, nome, sobrenome, email, usuario);
        } catch (DuplicateKeyException erro) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "O e-mail já está em uso");
        }
        boolean temArquivo = certificado != null && certificado.getOriginalFilename() != null
                && !certificado.getOriginalFilename().isEmpty();
        boolean temSenha = senha != null && !senha.isEmpty();
        if (temArquivo || temSenha) {
            if (!temArquivo || !temSenha) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Informe o arquivo e a senha do certificado");
            }
            try {
                cofre.salvarGlobal(usuario, certificado, senha, Boolean.TRUE.equals(permitirVencido));
            } catch (ErroAssinatura erro) {
                throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, erro.getMessage());
            }
        } else if (permitirVencido != null) {
            cofre.autorizarVencidoGlobal(usuario, permitirVencido);
        }
        return new Cadastro(nome, sobrenome, email);
    }

    private boolean emailValido(String email) {
        int arroba = email.indexOf('@');
        int ponto = email.indexOf('.', arroba + 2);
        return arroba > 0 && arroba == email.lastIndexOf('@')
                && ponto > arroba && ponto < email.length() - 1
                && email.chars().noneMatch(c -> c == ' ' || (c >= '\t' && c <= '\r'));
    }

    private String validarCampo(String valor, int limite, String nome) {
        String texto = valor == null ? "" : valor.strip();
        if (texto.isEmpty() || texto.length() > limite) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Confira o campo " + nome);
        }
        return texto;
    }

    record Cadastro(String nome, String sobrenome, String email) {}

    private int usuario(HttpServletRequest pedido) {
        var acesso = sessoes.buscar(pedido);
        if (acesso == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        return acesso.usuario();
    }

    record Registro(int id, String nome, String sobrenome, String email, String usuario) {}
}
