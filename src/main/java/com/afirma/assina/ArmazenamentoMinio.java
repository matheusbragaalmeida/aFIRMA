package com.afirma.assina;

import java.io.ByteArrayInputStream;
import java.util.UUID;

import io.minio.BucketExistsArgs;
import io.minio.GetObjectArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.RemoveObjectArgs;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;

@Service
public class ArmazenamentoMinio {
	private final MinioClient cliente;
	private final String recipiente;

	public ArmazenamentoMinio(Environment ambiente) {
		String enderecoServico = ambiente.getProperty("ASSINEAI_MINIO_ENDPOINT", "");
		String usuario = ambiente.getProperty("ASSINEAI_MINIO_ACCESS_KEY", "");
		String senha = ambiente.getProperty("ASSINEAI_MINIO_SECRET_KEY", "");
		recipiente = ambiente.getProperty("ASSINEAI_MINIO_BUCKET", "afirma-documentos");
		cliente = enderecoServico.isBlank() || usuario.isBlank() || senha.isBlank() ? null
				: MinioClient.builder().endpoint(enderecoServico).credentials(usuario, senha).build();
	}

	public boolean ativo() { return cliente != null; }

	public String guardar(UUID id, String versao, byte[] pdf) {
		return guardar(id, versao, pdf, "application/pdf", ".pdf");
	}

	String guardarImagem(UUID id, String versao, byte[] imagem) {
		return guardar(id, versao, imagem, "image/png", ".png");
	}

	private String guardar(UUID id, String versao, byte[] dados, String tipo, String extensao) {
		if (cliente == null) throw new IllegalStateException("MinIO não configurado");
		String chave = "assinaturas/" + id + "/" + versao + "-" + UUID.randomUUID() + extensao;
		try {
			if (!cliente.bucketExists(BucketExistsArgs.builder().bucket(recipiente).build()))
				cliente.makeBucket(MakeBucketArgs.builder().bucket(recipiente).build());
			cliente.putObject(PutObjectArgs.builder().bucket(recipiente).object(chave)
					.stream(new ByteArrayInputStream(dados), (long) dados.length, -1L)
					.contentType(tipo).build());
			return chave;
		} catch (Exception erro) { throw new IllegalStateException("Falha ao guardar documento no MinIO", erro); }
	}

	void remover(String chave) {
		try {
			cliente.removeObject(RemoveObjectArgs.builder().bucket(recipiente).object(chave).build());
		} catch (Exception erro) { throw new IllegalStateException("Falha ao remover documento do MinIO", erro); }
	}

	public byte[] ler(String chave) {
		if (cliente == null) throw new IllegalStateException("MinIO não configurado");
		try (var dados = cliente.getObject(GetObjectArgs.builder().bucket(recipiente).object(chave).build())) {
			return dados.readAllBytes();
		} catch (Exception erro) { throw new IllegalStateException("Falha ao ler documento do MinIO", erro); }
	}
}
