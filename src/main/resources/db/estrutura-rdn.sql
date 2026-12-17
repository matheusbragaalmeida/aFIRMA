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
