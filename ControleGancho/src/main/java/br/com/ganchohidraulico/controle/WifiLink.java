package br.com.ganchohidraulico.controle;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;

final class WifiLink implements Link {
    final String address;
    WifiLink(String ip, String port) {
        ip = ip.trim().replaceFirst("^http://", "").replaceFirst("/$", "");
        if (!ip.matches("[0-9]{1,3}(\\.[0-9]{1,3}){3}")) throw new IllegalArgumentException("Informe um endereço IPv4 válido.");
        for (String octet : ip.split("\\.")) if (Integer.parseInt(octet) > 255) throw new IllegalArgumentException("IP inválido.");
        if (!port.matches("[0-9]{1,5}") || Integer.parseInt(port) < 1 || Integer.parseInt(port) > 65535)
            throw new IllegalArgumentException("Informe uma porta entre 1 e 65535.");
        address = "http://" + ip + ":" + port;
    }
    private String get(String path) throws IOException {
        HttpURLConnection c = (HttpURLConnection)new URL(address + path).openConnection(Proxy.NO_PROXY);
        c.setUseCaches(false);
        c.setInstanceFollowRedirects(false);
        c.setConnectTimeout(650);
        c.setReadTimeout(650);
        try {
            int code = c.getResponseCode();
            if (code != 200) throw new IOException("HTTP " + code);
            try (InputStream in = c.getInputStream(); ByteArrayOutputStream data = new ByteArrayOutputStream()) {
                byte[] buf = new byte[256];
                int n;
                while ((n = in.read(buf)) != -1) {
                    if (data.size() + n > 1024) throw new IOException("Resposta muito longa");
                    data.write(buf, 0, n);
                }
                return new String(data.toByteArray(), StandardCharsets.UTF_8).trim();
            }
        } finally { c.disconnect(); }
    }
    public void open() throws IOException { MotorStatus.parse(status()); }
    public String motor(int id, int speed) throws IOException {
        return Link.expect(get("/motor?i=" + id + "&s=" + speed), "OK motor " + id + " velocidade " + speed);
    }
    public String stop() throws IOException { return Link.expect(get("/stop"), "OK todos os motores parados"); }
    public String status() throws IOException { return get("/status"); }
    public void close() {}
}
