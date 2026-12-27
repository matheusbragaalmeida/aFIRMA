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
