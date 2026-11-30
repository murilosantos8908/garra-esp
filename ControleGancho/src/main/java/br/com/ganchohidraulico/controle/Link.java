package br.com.ganchohidraulico.controle;

import java.io.IOException;

interface Link {
    void open() throws IOException;
    String motor(int id, int speed) throws IOException;
    String stop() throws IOException;
    String status() throws IOException;
    void close();
    static String expect(String value, String expected) throws IOException {
        if (!expected.equals(value)) throw new IOException("Resposta inesperada: " + value);
        return value;
    }
}
