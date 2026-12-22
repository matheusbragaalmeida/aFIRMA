CREATE TABLE IF NOT EXISTS "AssineAi" (
    "AssineAiId" uuid PRIMARY KEY,
    "AssineAiNome" varchar(255),
    "AssineAiNomeEmpresa" varchar(120) NOT NULL,
    "AssineAiNomeDocumento" varchar(255) NOT NULL,
    "AssineAiResponsavel" varchar(255),
    "AssineAiCriador" varchar(255) NOT NULL,
    "AssineAiStatus" varchar(255),
    "AssineAiQuantidadeDocumentoAssinado" integer CHECK ("AssineAiQuantidadeDocumentoAssinado" >= 0),
    "AssineAiCriadaEm" timestamptz NOT NULL,
    "AssineAiExpiraEm" timestamptz NOT NULL,
    "AssineAiFinalizadaEm" timestamptz,
    "AssineAiCanceladaEm" timestamptz,
    "AssineAiExcluidaEm" timestamptz,
    "AssineAiReterEvidenciasAte" timestamptz,
    "AssineAiMotivoCancelamento" varchar(500),
    "AssineAiRegraPublicacaoId" uuid,
    "AssineAiConfiguracaoRegistro" text,
    "AssineAiEmpresaAssinouEm" timestamptz,
    "AssineAiEmpresaTitularCertificado" text,
    "AssineAiEmpresaSerieCertificado" varchar(255)
);
@@

CREATE TABLE IF NOT EXISTS "AssineAiDocumentos" (
    "DocumentoId" uuid PRIMARY KEY,
    "AssineAiId" uuid NOT NULL REFERENCES "AssineAi" ("AssineAiId"),
    "DocumentoTitulo" varchar(255) NOT NULL,
    "DocumentoOrdem" integer NOT NULL CHECK ("DocumentoOrdem" > 0),
    "DocumentoPaginaInicio" integer CHECK ("DocumentoPaginaInicio" > 0),
    "DocumentoPaginaFim" integer CHECK ("DocumentoPaginaFim" > 0),
    "DocumentoOriginalChaveMinio" text NOT NULL,
    "DocumentoAtualChaveMinio" text,
    "DocumentoAssinadoChaveMinio" text,
    "DocumentoColecaoDeDivArrastavel" jsonb,
    "DocumentoHashDoPDFOriginal" char(64) NOT NULL,
    "DocumentoCriptografiaChavePublica" text,
    "DocumentoCriptografiaAssinatura" text,
    "DocumentoResumoTokenAutenticacao" char(64) UNIQUE,
    "DocumentoCriadoEm" timestamptz NOT NULL,
    UNIQUE ("AssineAiId", "DocumentoOrdem"),
    CHECK ("DocumentoPaginaFim" >= "DocumentoPaginaInicio")
);
@@

CREATE TABLE IF NOT EXISTS "AssineAiSignatarios" (
    "SignatarioId" uuid PRIMARY KEY,
    "AssineAiId" uuid NOT NULL REFERENCES "AssineAi" ("AssineAiId"),
    "SignatarioNome" varchar(255) NOT NULL,
    "SignatarioEmail" varchar(254) NOT NULL,
    "SignatarioCPF" text,
    "SignatarioRG" text,
    "SignatarioWhatsApp" text,
    "SignatarioQualificacao" text,
    "SignatarioPapel" text,
    "SignatarioRepresentado" text,
    "SignatarioFundamentoRepresentacao" text,
    "SignatarioFormasAutenticacao" text[],
    "SignatarioFormasNotificacao" text[],
    "SignatarioResumoConvite" char(64) UNIQUE,
    "SignatarioConviteExpiraEm" timestamptz,
    "SignatarioUltimoAcessoEm" timestamptz,
    "SignatarioQuantidadeAcessos" integer NOT NULL DEFAULT 0 CHECK ("SignatarioQuantidadeAcessos" >= 0),
    "SignatarioStatus" text,
    "SignatarioCriadoEm" timestamptz NOT NULL,
    "SignatarioAutenticadoEm" timestamptz,
    "SignatarioAssinadoEm" timestamptz,
    "SignatarioRecusadoEm" timestamptz,
    "SignatarioMotivoRecusa" text,
    "SignatarioAutenticadoVia" text,
    "SignatarioTextoAceite" text,
    "SignatarioIp" text,
    "SignatarioDispositivo" text,
    "SignatarioResumoDocumentoAceito" char(64),
    "SignatarioAssinaturaChaveMinio" text,
    "SignatarioRubricaChaveMinio" text,
    "SignatarioSelfieChaveMinio" text
);
@@

CREATE INDEX IF NOT EXISTS "AssineAiSignatariosAssineAiId"
    ON "AssineAiSignatarios" ("AssineAiId");
@@

CREATE TABLE IF NOT EXISTS "AssineAiHistoricos" (
    "HistoricoId" uuid PRIMARY KEY,
    "AssineAiId" uuid NOT NULL REFERENCES "AssineAi" ("AssineAiId"),
    "SignatarioId" uuid REFERENCES "AssineAiSignatarios" ("SignatarioId"),
    "HistoricoAcao" text NOT NULL,
    "HistoricoStatus" text,
    "HistoricoOcorridoEm" timestamptz NOT NULL,
    "HistoricoIp" inet,
    "HistoricoDispositivo" text,
    "HistoricoAutor" text,
    "HistoricoDados" jsonb
);
@@

CREATE INDEX IF NOT EXISTS "AssineAiHistoricosProcessoData"
    ON "AssineAiHistoricos" ("AssineAiId", "HistoricoOcorridoEm");
@@

CREATE TABLE IF NOT EXISTS "AssineAiEntregas" (
    "EntregaId" uuid PRIMARY KEY,
    "SignatarioId" uuid NOT NULL REFERENCES "AssineAiSignatarios" ("SignatarioId"),
    "EntregaCanal" text NOT NULL CHECK ("EntregaCanal" = 'EMAIL'),
    "EntregaConviteCifrado" bytea,
    "EntregaEstado" text NOT NULL CHECK ("EntregaEstado" IN
        ('PENDENTE','RESERVADA','ENVIANDO','ACEITA','CONFIRMADA','INCERTA','FALHOU','CANCELADA')),
    "EntregaTentativas" integer NOT NULL DEFAULT 0 CHECK ("EntregaTentativas" >= 0),
    "EntregaReserva" uuid,
    "EntregaReservaAte" timestamptz,
    "EntregaProximaTentativaEm" timestamptz,
    "EntregaCriadaEm" timestamptz NOT NULL,
    "EntregaAtualizadaEm" timestamptz NOT NULL,
    "EntregaAceitaEm" timestamptz,
    "EntregaConfirmadaEm" timestamptz,
    UNIQUE ("SignatarioId", "EntregaCanal")
);
@@

CREATE INDEX IF NOT EXISTS "AssineAiEntregasPendentes"
    ON "AssineAiEntregas" ("EntregaCriadaEm")
    WHERE "EntregaEstado" IN ('PENDENTE','RESERVADA','ENVIANDO');
@@
