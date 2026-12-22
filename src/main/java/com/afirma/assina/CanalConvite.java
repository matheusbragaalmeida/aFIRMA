package com.afirma.assina;

interface CanalConvite {
    String impedimento();
    void enviar(String destinatario, String chave);

    // Só usar quando há certeza de que o servidor não aceitou a mensagem.
    class Recusa extends RuntimeException {
        final boolean temporaria;
        Recusa(boolean temporaria) { this.temporaria = temporaria; }
    }
}
