package br.com.ganchohidraulico.controle;

import java.io.IOException;
import java.util.Arrays;

final class MotorStatus {
    final int[] speeds = new int[4];
    static MotorStatus parse(String body) throws IOException {
        MotorStatus result = new MotorStatus();
        boolean[] seen = new boolean[4];
        for (String line : body.trim().split("\\r?\\n")) {
            if (!line.matches("motor[1-4]=-?[0-9]{1,3}")) throw new IOException("Status inválido");
            int index = line.charAt(5) - '1';
            int speed = Integer.parseInt(line.substring(7));
            if (seen[index] || Math.abs(speed) > 255) throw new IOException("Velocidade inválida");
            seen[index] = true;
            result.speeds[index] = speed;
        }
        for (boolean present : seen) if (!present) throw new IOException("Status incompleto");
        return result;
    }
    boolean stopped() { return Arrays.equals(speeds, new int[4]); }
}
