"""Regressões da aprovação de telas no índice e no CI."""

import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

GUARD = Path(__file__).resolve().parents[1] / 'scripts/telas-guard.py'
PAGINA = 'src/main/resources/templates/paginas/convite.html'
CONTROLE = 'src/main/java/Controle.java'
LEGADO = '''
@Controller
class Controle {
    @GetMapping("/existente")
    String existente() { return "paginas/existente"; }
}
'''


class TesteTelas(unittest.TestCase):
    def setUp(self):
        pasta = tempfile.TemporaryDirectory()
        self.addCleanup(pasta.cleanup)
        self.repo = Path(pasta.name)
        self.git('init', '-q')
        self.git('config', 'user.name', 'Teste')
        self.git('config', 'user.email', 'teste@example.invalid')
        self.gravar(CONTROLE, LEGADO)
        self.gravar('DESIGN.md', '# Design\n')
        self.git('add', '.')
        self.git('commit', '-qm', 'Base')
        self.base = self.git('rev-parse', 'HEAD').stdout.strip()

    def git(self, *args):
        return subprocess.run(['git', *args], cwd=self.repo, capture_output=True, text=True, check=True)

    def gravar(self, caminho, texto):
        arquivo = self.repo / caminho
        arquivo.parent.mkdir(parents=True, exist_ok=True)
        arquivo.write_text(texto)

    def guard(self, *args):
        return subprocess.run([sys.executable, str(GUARD), *args], cwd=self.repo, capture_output=True, text=True)

    def test_exige_aprovacao_no_indice_e_no_ci(self):
        self.gravar(PAGINA, '')
        self.gravar(CONTROLE, LEGADO.replace('"/existente"', '{"/existente", "/convite/{token}"}'))
        self.git('add', '.')
        recusado = self.guard()
        self.assertEqual(recusado.returncode, 1)
        self.assertIn(f'template:{PAGINA}', recusado.stderr)
        self.assertIn('rota:/convite/{token}', recusado.stderr)
        self.assertNotIn('rota:/existente', recusado.stderr)
        self.git('commit', '-qm', 'Tela sem aceite em fixture')
        self.assertEqual(self.guard('--base', self.base).returncode, 1)

        self.gravar('DESIGN.md', f'''
| `template:{PAGINA}` | Convite legado | Manter desenho anterior | aceite explícito na issue #1 |
| `rota:/convite/{{token}}` | Rota anterior | Reusar o convite | pendente |
''')
        self.assertEqual(self.guard().returncode, 0)
        self.assertEqual(self.guard('--base', self.base).returncode, 1)
        self.gravar('DESIGN.md', (self.repo / 'DESIGN.md').read_text().replace('pendente', 'aceite explícito na issue #1'))
        self.git('add', 'DESIGN.md')
        self.git('commit', '-qm', 'Aceite em fixture')
        self.assertEqual(self.guard('--base', self.base).returncode, 0)

    def test_reconhece_prefixo_e_preserva_apis_e_rotas_movidas(self):
        self.gravar(CONTROLE, '''
@Controller
@RequestMapping("/assineai")
class Controle {
    @GetMapping
    String principal() { return "paginas/principal"; }

    @ResponseBody
    @GetMapping("/texto")
    String texto() { return "resposta"; }

    // @GetMapping("/comentario") String comentario() { return "ignorado"; }

    @GetMapping("/dados")
    ResponseEntity<String> dados() { return ResponseEntity.ok("dados"); }
}
''')
        self.gravar('src/main/java/ControleMovido.java', LEGADO)
        self.gravar('src/main/resources/templates/fragmentos/item.html', '<span>Item</span>')
        self.git('add', '.')
        recusado = self.guard()
        self.assertEqual(recusado.returncode, 1)
        self.assertIn('rota:/assineai', recusado.stderr)
        for trecho in ['rota:/existente', '/texto', '/dados', '/comentario', 'fragmentos/']:
            self.assertNotIn(trecho, recusado.stderr)


if __name__ == '__main__':
    unittest.main()
