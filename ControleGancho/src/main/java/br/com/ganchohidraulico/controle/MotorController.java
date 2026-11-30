package br.com.ganchohidraulico.controle;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

final class MotorController {
    enum Direction {
        SUBIR(1,1,1), DESCER(1,-1,-1), ABRIR(3,1,-1), FECHAR(3,-1,1);
        final int first, a, b;
        Direction(int first, int a, int b) { this.first=first; this.a=a; this.b=b; }
    }
    enum State { OFF, CONNECTING, READY }
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final SafetyManager safety = new SafetyManager();
    private final Runnable render;
    private volatile Link link;
    private volatile State state = State.OFF;
    private final AtomicBoolean busy = new AtomicBoolean();
    private Direction direction;
    private long ticket, nextPoll;
    private boolean stopping;
    int speed = 64;
    String message = "Conecte o ESP32 para habilitar os movimentos.", reply = "—";
    MotorStatus motors;

    MotorController(Runnable render) { this.render = render; }
    State state() { return state; }
    boolean enabled() { return state == State.READY && !stopping; }
    private void post(Link session, Runnable action) {
        ui.post(() -> { if (link == session) { action.run(); render.run(); } });
    }
    void connect(Link session) {
        if (state != State.OFF) return;
        link = session;
        state = State.CONNECTING;
        message = "Verificando o ESP32…";
        reply = "—";
        motors = null;
        render.run();
        io.execute(() -> {
            try {
                session.open();
                if (link != session) return;
                String ack = session.stop();
                post(session, () -> {
                    state = State.READY;
                    stopped(ack);
                    ui.post(tick);
                });
            } catch (Exception e) { fail(session, e); }
        });
    }
    private void stopped(String ack) {
        motors = new MotorStatus();
        reply = ack;
        stopping = false;
        message = "Parada confirmada pelo ESP32";
    }
    void press(Direction d) {
        if (!enabled() || safety.moving()) return;
        direction = d;
        ticket = safety.begin();
        message = "Comando ativo · " + d.name();
        render.run();
        ui.removeCallbacks(tick);
        tick.run();
    }
    boolean moving() { return safety.moving(); }
    void stop() {
        safety.halt();
        if (state != State.READY || stopping) return;
        Link session = link;
        stopping = true;
        message = "Aguardando confirmação de parada…";
        render.run();
        io.execute(() -> {
            if (link != session) return;
            try {
                String ack = session.stop();
                post(session, () -> stopped(ack));
            } catch (Exception e) { fail(session, e); }
        });
    }
    private final Runnable tick = new Runnable() {
        public void run() {
            Link session = link;
            if (state != State.READY || session == null) return;
            boolean movement = safety.moving();
            boolean poll = SystemClock.elapsedRealtime() >= nextPoll;
            if (!stopping && (movement || poll) && busy.compareAndSet(false,true)) {
                long current = ticket;
                Direction d = direction;
                int v = SafetyManager.speed(speed);
                long issued = SystemClock.elapsedRealtime();
                if (poll) nextPoll = issued + 1000;
                io.execute(() -> {
                    try {
                        if (link != session) return;
                        if (movement && safety.active(current)) {
                            for (int i = 0; i < 2; i++) {
                                if (!safety.active(current)) return;
                                if (SystemClock.elapsedRealtime() - issued > 900)
                                    throw new java.io.IOException("Comando expirado");
                                int id = d.first + i, signed = v * (i == 0 ? d.a : d.b);
                                String ack = session.motor(id, signed);
                                post(session, () -> {
                                    if (safety.active(current)) { motors.speeds[id-1] = signed; reply = ack; }
                                });
                            }
                        }
                        if (poll && (!movement || safety.active(current))) {
                            String body = session.status();
                            if (body != null) {
                                MotorStatus status = MotorStatus.parse(body);
                                post(session, () -> {
                                    if (stopping) return;
                                    motors = status;
                                    reply = body.replace("\n", "  ");
                                    if (!moving()) message = status.stopped() ? "Parada confirmada pelo ESP32" : "Atenção · motores acionados";
                                });
                            }
                        }
                    } catch (Exception e) { fail(session, e); }
                    finally { busy.set(false); }
                });
            }
            ui.postDelayed(this, 300);
        }
    };
    // Executado na fila de E/S. Invalida movimentos antes da tentativa de parada.
    private void fail(Link session, Exception error) {
        if (link != session) return;
        safety.halt();
        state = State.OFF;
        String detail = error.getLocalizedMessage();
        ui.post(() -> {
            if (link == session) {
                link = null;
                ui.removeCallbacks(tick);
                motors = null;
                stopping = false;
                message = "Falha de conexão · " + detail + ". Parada sem confirmação.";
                render.run();
            }
        });
        try { session.stop(); } catch (Exception ignored) {} finally { session.close(); }
    }
    void disconnect() {
        safety.halt();
        Link session = link;
        link = null;
        state = State.OFF;
        stopping = false;
        motors = null;
        ui.removeCallbacks(tick);
        if (session != null) {
            message = "Desconectado · verifique a parada no equipamento.";
            render.run();
            io.execute(() -> {
                try { session.stop(); } catch (Exception ignored) {} finally { session.close(); }
            });
        }
    }
    void destroy() { disconnect(); io.shutdown(); }
}
