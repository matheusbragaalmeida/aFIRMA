package com.afirma.assina;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
final class ExclusaoEngenharia {
    private final Path raiz;
    private final String validador;
    private record Previa(String revisao, String caminho, String motivo, String chave, java.time.Instant vence) {}
    private Previa previa;

    ExclusaoEngenharia(@Value("${APP_ENGENHARIA_REPO:}") String pasta,
                       @Value("${APP_ENGENHARIA_VALIDADOR:}") String validador) {
        this.raiz = pasta.isBlank() ? null : Path.of(pasta).toAbsolutePath().normalize();
        this.validador = validador;
    }

    List<InventarioEngenharia.Arquivo> listar() throws IOException {
        if (raiz == null) throw new IOException("Repositório não configurado");
        return InventarioEngenharia.listar(raiz);
    }

    record Pedido(String caminho, String justificativa, String revisao) {}
    record Resultado(String mensagem, String revisao, boolean excluido) {}

    private static void exigir(boolean valido, String motivo) {
        if (!valido) throw new ResponseStatusException(HttpStatus.CONFLICT, motivo);
    }

    private String git(String... argumentos) throws IOException, InterruptedException {
        var comando = new java.util.ArrayList<>(List.of("git", "--no-optional-locks"));
        comando.addAll(List.of(argumentos));
        var processo = new ProcessBuilder(comando).directory(raiz.toFile())
                .redirectError(ProcessBuilder.Redirect.DISCARD).start();
        String saida = processo.inputReader().lines().collect(java.util.stream.Collectors.joining("\n"));
        exigir(processo.waitFor() == 0, "Confira a branch local e o versionamento do arquivo.");
        return saida;
    }

    private String conferir(String caminho) throws IOException, InterruptedException {
        exigir(caminho != null && caminho.matches("[a-zA-Z0-9_./-]+")
                && listar().stream().anyMatch(a -> a.caminho().equals(caminho)), "Arquivo fora do inventário.");
        exigir(git("rev-parse", "--show-prefix").isEmpty(), "Selecione a raiz do repositório.");
        var branch = git("branch", "--show-current");
        exigir(branch.matches("[1-9][0-9]*-.+"), "Abra uma branch local com o número da issue.");
        exigir(git("ls-files", "--error-unmatch", "--", caminho).equals(caminho), "Arquivo sem versão recuperável.");
        exigir(git("status", "--porcelain", "--untracked-files=normal").isEmpty(),
                "Preserve as alterações locais antes de excluir. A validação requer uma branch limpa.");
        exigir(git("hash-object", "--no-filters", "--", caminho).equals(git("rev-parse", "HEAD:" + caminho)),
                "O conteúdo local mudou. Atualize a grade.");
        return branch + "@" + git("rev-parse", "HEAD");
    }

    synchronized Resultado processar(Pedido pedido) throws IOException, InterruptedException {
        String caminho = pedido.caminho();
        exigir(pedido.justificativa() != null && !pedido.justificativa().isBlank()
                && pedido.justificativa().length() <= 500, "Informe uma justificativa de até 500 caracteres.");
        String revisao = conferir(caminho);
        String nome = Path.of(caminho).getFileName().toString();
        // A pesquisa de dependências usa apenas nomes de arquivos, sem revelar o conteúdo.
        var busca = new ProcessBuilder("git", "grep", "-IlF", "-e", nome.substring(0, nome.lastIndexOf('.')),
                "--", ".", ":(exclude,literal)" + caminho).directory(raiz.toFile())
                .redirectError(ProcessBuilder.Redirect.DISCARD).start();
        var referencias = busca.inputReader().lines().limit(1000).collect(java.util.stream.Collectors.joining(", "));
        if (!referencias.isEmpty()) {
            busca.destroyForcibly();
            return new Resultado("Revise e remova as referências antes de excluir em " + referencias, null, false);
        }
        exigir(busca.waitFor() == 1, "Não foi possível conferir as dependências.");
        exigir(!validador.isBlank() && Path.of(validador).isAbsolute() && Files.isExecutable(Path.of(validador))
                && !Path.of(validador).toRealPath().startsWith(raiz.toRealPath()),
                "Configure o validador isolado fora da branch.");
        if (pedido.revisao() != null) {
            var aprovada = previa;
            previa = null;
            exigir(aprovada != null && aprovada.chave().equals(pedido.revisao())
                    && aprovada.vence().isAfter(java.time.Instant.now())
                    && aprovada.revisao().equals(revisao) && aprovada.caminho().equals(caminho)
                    && aprovada.motivo().equals(pedido.justificativa()), "Prévia inválida. Valide novamente.");
        }
        var processo = new ProcessBuilder(validador, caminho, revisao.substring(revisao.lastIndexOf('@') + 1))
                .directory(raiz.toFile()).redirectOutput(ProcessBuilder.Redirect.DISCARD)
                .redirectError(ProcessBuilder.Redirect.DISCARD).start();
        if (!processo.waitFor(180, TimeUnit.SECONDS)) {
            processo.destroyForcibly();
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A validação excedeu o tempo limite.");
        }
        exigir(processo.exitValue() == 0, "Validação não aprovada. Confira os testes e o estado das migrações.");
        exigir(revisao.equals(conferir(caminho)), "A revisão mudou. Valide novamente.");
        if (pedido.revisao() == null) {
            previa = new Previa(revisao, caminho, pedido.justificativa(), UUID.randomUUID().toString(),
                    java.time.Instant.now().plusSeconds(600));
            return new Resultado("Nenhuma referência localizada. Validação aprovada em " + revisao, previa.chave(), false);
        }
        var destino = Path.of(git("rev-parse", "--absolute-git-dir")).resolve("engenharia-excluidos")
                .resolve(UUID.randomUUID().toString());
        Files.createDirectories(destino);
        Files.writeString(destino.resolve("motivo.txt"), revisao + "\n" + caminho + "\n" + pedido.justificativa());
        Files.move(raiz.resolve(caminho), destino.resolve("arquivo"), StandardCopyOption.ATOMIC_MOVE);
        return new Resultado("Exclusão local concluída. Commit pendente.", null, true);
    }
}
