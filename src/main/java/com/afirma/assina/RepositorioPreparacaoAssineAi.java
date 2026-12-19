package com.afirma.assina;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class RepositorioPreparacaoAssineAi {
    private final JdbcTemplate banco;

    RepositorioPreparacaoAssineAi(JdbcTemplate banco) {
        this.banco = banco;
    }

    Cadastro buscarCadastro(int usuario) {
        return banco.queryForObject("""
            SELECT "GlobalNomeUsuario", "GlobalSobrenomeUsuario", "GlobalEmailUsuario"
            FROM "GLOBAL" WHERE "GlobalId" = ?
            """, (linha, indice) -> new Cadastro(linha.getString(1), linha.getString(2), linha.getString(3)), usuario);
    }

    record Cadastro(String nome, String sobrenome, String email) {}
}
