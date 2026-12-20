package com.afirma.assina;

import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

final class InventarioEngenharia {
    private static final Set<String> IGNORAR = Set.of(".git", "node_modules", "target", ".venv", "build", "dist");
    private static final Pattern TESTE = Pattern.compile(
            "src/test/(java|kotlin)/(.*/)?(Test[^/]*|[^/]+(Test|Tests|Teste|Testes|IT))\\.(java|kt)"
            + "|(.*/)?[^/]+\\.(test|spec|browser)\\.[cm]?[jt]sx?"
            + "|(.*/)?(tests?|__tests__)/(.*?/)?(test[-_][^/]+|[^/]+_test)\\.(py|sh|js|ts)"
            + "|scripts/Verificar[A-Z][A-Za-z0-9_]*\\.java"
            + "|scripts/testar-[^/]+\\.(sh|py|[cm]?[jt]s)");
    private static final Pattern MIGRACAO = Pattern.compile(
            "(.*/)?(migration|migrations|migracoes)/(.*/)?(V[0-9][0-9._]*|R|U[0-9][0-9._]*)__[^/]+\\.(sql|java)"
            + "|(.*/)?(migrations|migracoes)/[0-9]+[-_][^/]+\\.(sql|py|[jt]s)");

    record Arquivo(String caminho, String categoria) {}

    static List<Arquivo> listar(Path raiz) throws IOException {
        if (Files.isSymbolicLink(raiz) || !Files.isRegularFile(raiz.resolve("pom.xml")))
            throw new IOException("Repositório indisponível");
        var itens = new ArrayList<Arquivo>();
        Files.walkFileTree(raiz, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult preVisitDirectory(Path pasta, BasicFileAttributes atributos) {
                return !pasta.equals(raiz) && IGNORAR.contains(pasta.getFileName().toString())
                        ? FileVisitResult.SKIP_SUBTREE : FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path arquivo, BasicFileAttributes atributos) {
                if (atributos.isRegularFile()) {
                    String caminho = raiz.relativize(arquivo).toString().replace(java.io.File.separatorChar, '/');
                    if (MIGRACAO.matcher(caminho).matches()) itens.add(new Arquivo(caminho, "Migrações"));
                    else if (TESTE.matcher(caminho).matches()) itens.add(new Arquivo(caminho, "Testes"));
                }
                return FileVisitResult.CONTINUE;
            }
        });
        itens.sort(Comparator.comparing(Arquivo::caminho));
        return List.copyOf(itens);
    }
}
