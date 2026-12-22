CREATE TABLE IF NOT EXISTS "Agente" (
    "AgenteId" bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    "AgenteNome" varchar(100) NOT NULL CHECK (btrim("AgenteNome") <> ''),
    "AgenteInstrucoes" text,
    "AgenteProvedor" varchar(80),
    "AgenteModelo" varchar(120),
    "AgenteTemperatura" numeric(3,2) CHECK ("AgenteTemperatura" BETWEEN 0 AND 2),
    "AgenteChat" boolean NOT NULL DEFAULT false,
    "AgenteWhatsApp" boolean NOT NULL DEFAULT false,
    "AgenteEstado" varchar(10) NOT NULL DEFAULT 'RASCUNHO' CHECK ("AgenteEstado" IN ('RASCUNHO','ATIVO','PAUSADO')),
    "AgenteVersao" bigint NOT NULL DEFAULT 1 CHECK ("AgenteVersao" > 0)
);
@@
