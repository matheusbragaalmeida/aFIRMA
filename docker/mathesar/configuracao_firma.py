from config.settings.production import *  # noqa: F403

INSTALLED_APPS = [*INSTALLED_APPS, "conexao_firma.ConexaoFirmaConfig"]  # noqa: F405
ROOT_URLCONF = "urls_firma"
