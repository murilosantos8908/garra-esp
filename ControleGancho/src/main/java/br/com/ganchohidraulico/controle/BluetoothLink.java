package br.com.ganchohidraulico.controle;

import android.bluetooth.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.*;

final class BluetoothLink implements Link {
    private final BluetoothDevice device;
    private BluetoothSocket socket;
    private final BlockingQueue<String> replies = new ArrayBlockingQueue<>(8);
    private volatile boolean broken;
    private final ScheduledExecutorService timer = Executors.newSingleThreadScheduledExecutor();

    BluetoothLink(BluetoothDevice device) { this.device = device; }
    public void open() throws IOException {
        socket = device.createRfcommSocketToServiceRecord(UUID.fromString("00001101-0000-1000-8000-00805F9B34FB"));
        ScheduledFuture<?> timeout = timer.schedule(this::closeSocket, 7, TimeUnit.SECONDS);
        try { socket.connect(); } finally { timeout.cancel(false); }
        InputStream input = socket.getInputStream();
        new Thread(() -> {
            StringBuilder line = new StringBuilder();
            try {
                int ch;
                while ((ch = input.read()) != -1) {
                    if (ch == '\n') {
                        if (!replies.offer(line.toString().trim())) break;
                        line.setLength(0);
                    } else if (line.length() >= 160) break;
                    else line.append((char)ch);
                }
            } catch (IOException ignored) {
            } finally { broken = true; replies.offer(""); }
        }, "Leitura SPP").start();
    }
    private String send(String command, String expected) throws IOException {
        if (socket == null || !socket.isConnected()) throw new IOException("Bluetooth desconectado");
        ScheduledFuture<?> timeout = timer.schedule(this::closeSocket, 1, TimeUnit.SECONDS);
        try {
            socket.getOutputStream().write((command + "\n").getBytes(StandardCharsets.US_ASCII));
            String reply = replies.poll(700, TimeUnit.MILLISECONDS);
            if (reply == null || reply.isEmpty()) throw new IOException("Sem confirmação Bluetooth");
            return Link.expect(reply, expected);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Conexão interrompida", e);
        } finally { timeout.cancel(false); }
    }
    public String motor(int id, int speed) throws IOException {
        return send(id + "," + speed, "OK motor " + id + " velocidade " + speed);
    }
    public String stop() throws IOException { return send("stop", "OK stop"); }
    public String status() throws IOException {
        if (broken) throw new IOException("Bluetooth desconectado");
        return null;
    }
    private void closeSocket() { try { if (socket != null) socket.close(); } catch (IOException ignored) {} }
    public void close() { closeSocket(); timer.shutdownNow(); }
}
