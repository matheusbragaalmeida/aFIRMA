CREATE TABLE IF NOT EXISTS "Rdn" (
    "RdnId" uuid PRIMARY KEY,
    "RdnChave" varchar(80) NOT NULL,
    "RdnNome" varchar(120) NOT NULL,
    "RdnVersao" integer NOT NULL CHECK ("RdnVersao" >= 0),
    "RdnBpmn" text NOT NULL,
    "RdnRevisao" bigint NOT NULL DEFAULT 1 CHECK ("RdnRevisao" >= 1),
    "RdnAtualizadaEm" timestamptz NOT NULL DEFAULT clock_timestamp(),
    "RdnPublicadaEm" timestamptz,
    "RdnPublicadaPor" integer REFERENCES "GLOBAL" ("GlobalId"),
    UNIQUE ("RdnChave", "RdnVersao"),
    CHECK (
        ("RdnVersao" = 0 AND "RdnPublicadaEm" IS NULL AND "RdnPublicadaPor" IS NULL)
        OR ("RdnVersao" > 0 AND "RdnPublicadaEm" IS NOT NULL AND "RdnPublicadaPor" IS NOT NULL)
    )
);
@@

CREATE TABLE IF NOT EXISTS "RdnInstancias" (
    "RdnInstanciaId" uuid PRIMARY KEY,
    "RdnId" uuid NOT NULL REFERENCES "Rdn" ("RdnId"),
    "DefinicaoId" varchar(255),
    "InstanciaExternaId" varchar(255) UNIQUE,
    "TipoNegocio" varchar(80) NOT NULL,
    "NegocioId" uuid,
    "Estado" varchar(30) NOT NULL,
    "CriadaEm" timestamptz NOT NULL,
    "AtualizadaEm" timestamptz NOT NULL
);
@@
CREATE TABLE IF NOT EXISTS "RdnComandos" (
    "RdnComandoId" uuid PRIMARY KEY,
    "RdnInstanciaId" uuid NOT NULL REFERENCES "RdnInstancias" ("RdnInstanciaId"),
    "Tipo" varchar(80) NOT NULL,
    "ChaveIdempotencia" uuid NOT NULL UNIQUE,
    "Estado" varchar(30) NOT NULL,
    "Resultado" jsonb,
    "Erro" text,
    "CriadoEm" timestamptz NOT NULL,
    "ReconciliadoEm" timestamptz
);
@@

CREATE TABLE IF NOT EXISTS "RdnEventos" (
    "RdnEventoId" uuid PRIMARY KEY,
    "Sequencia" bigint GENERATED ALWAYS AS IDENTITY UNIQUE NOT NULL,
    "RdnId" uuid NOT NULL REFERENCES "Rdn" ("RdnId"),
    "RdnInstanciaId" uuid NOT NULL REFERENCES "RdnInstancias" ("RdnInstanciaId"),
    "ElementoId" varchar(255),
    "OcorrenciaId" uuid NOT NULL,
    "RdnComandoId" uuid REFERENCES "RdnComandos" ("RdnComandoId"),
    "EventoCausaId" uuid CHECK ("EventoCausaId" <> "RdnEventoId"),
    "AtorTipo" varchar(30) NOT NULL,
    "AtorId" varchar(255),
    "GlobalId" integer REFERENCES "GLOBAL" ("GlobalId"),
    "Origem" varchar(40) NOT NULL,
    "OrigemId" varchar(255) NOT NULL,
    "TipoEvento" varchar(100) NOT NULL,
    "OcorridoEm" timestamptz NOT NULL,
    "RecebidoEm" timestamptz NOT NULL DEFAULT clock_timestamp(),
    "ObjetoTipo" varchar(100),
    "ObjetoId" varchar(255),
    "Dados" jsonb NOT NULL DEFAULT '{}' CHECK (jsonb_typeof("Dados") = 'object'),
    "PoliticaCaptura" jsonb NOT NULL DEFAULT '{}' CHECK (jsonb_typeof("PoliticaCaptura") = 'object'),
    "PoliticaFalha" varchar(30) NOT NULL CHECK ("PoliticaFalha" IN ('SINALIZAR_LACUNA','ENFILEIRAR','BLOQUEAR')),
    "VersaoFormato" smallint NOT NULL DEFAULT 1 CHECK ("VersaoFormato" >= 1),
    "HistoricoOrigemId" uuid
);
@@
CREATE TABLE IF NOT EXISTS "RdnEventosPendentes" (
    "RdnEventoId" uuid PRIMARY KEY,
    "RdnInstanciaId" uuid NOT NULL REFERENCES "RdnInstancias" ("RdnInstanciaId"),
    "Origem" varchar(40) NOT NULL,
    "OrigemId" varchar(255) NOT NULL,
    "Evento" jsonb NOT NULL CHECK (jsonb_typeof("Evento") = 'object'),
    "Estado" varchar(30) NOT NULL DEFAULT 'PENDENTE' CHECK ("Estado" IN ('PENDENTE','PROCESSANDO','FALHA')),
    "Tentativas" integer NOT NULL DEFAULT 0 CHECK ("Tentativas" >= 0),
    "CriadoEm" timestamptz NOT NULL DEFAULT clock_timestamp(),
    "UltimaTentativaEm" timestamptz,
    "ProximaTentativaEm" timestamptz NOT NULL DEFAULT clock_timestamp(),
    "ReservadoPor" uuid,
    "ReservadoAte" timestamptz,
    "CodigoErro" varchar(100),
    "VersaoFormato" smallint NOT NULL DEFAULT 1 CHECK ("VersaoFormato" >= 1),
    CHECK (("ReservadoPor" IS NULL) = ("ReservadoAte" IS NULL))
);
@@
CREATE INDEX IF NOT EXISTS "RdnEventosInstancia" ON "RdnEventos" ("RdnInstanciaId", "Sequencia");
@@
CREATE INDEX IF NOT EXISTS "RdnEventosRegra" ON "RdnEventos" ("RdnId", "OcorridoEm");
@@
CREATE INDEX IF NOT EXISTS "RdnEventosElemento" ON "RdnEventos" ("RdnId", "ElementoId", "OcorridoEm") WHERE "ElementoId" IS NOT NULL;
@@
CREATE INDEX IF NOT EXISTS "RdnEventosOcorrencia" ON "RdnEventos" ("OcorrenciaId", "Sequencia");
@@
CREATE INDEX IF NOT EXISTS "RdnEventosUsuario" ON "RdnEventos" ("GlobalId", "OcorridoEm") WHERE "GlobalId" IS NOT NULL;
@@
CREATE INDEX IF NOT EXISTS "RdnEventosCausa" ON "RdnEventos" ("EventoCausaId") WHERE "EventoCausaId" IS NOT NULL;
@@
CREATE INDEX IF NOT EXISTS "RdnEventosComando" ON "RdnEventos" ("RdnComandoId") WHERE "RdnComandoId" IS NOT NULL;
@@
CREATE UNIQUE INDEX IF NOT EXISTS "RdnEventosHistorico" ON "RdnEventos" ("Origem", "HistoricoOrigemId") WHERE "HistoricoOrigemId" IS NOT NULL;
@@
CREATE INDEX IF NOT EXISTS "RdnEventosFila" ON "RdnEventosPendentes" ("Estado", "ProximaTentativaEm");
@@
CREATE INDEX IF NOT EXISTS "RdnEventosReserva" ON "RdnEventosPendentes" ("ReservadoAte") WHERE "ReservadoAte" IS NOT NULL;
@@
CREATE INDEX IF NOT EXISTS "RdnEventosPendencia" ON "RdnEventosPendentes" ("RdnInstanciaId", "CriadoEm");
@@
