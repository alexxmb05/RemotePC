package mando;

import com.sun.jna.platform.win32.*;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@SpringBootApplication
@RestController
public class Main {
    public static void main(String[] args) {
        SpringApplication.run(Main.class, args);
    }

    @PostMapping("/api/{accion}")
    public void controlar(@PathVariable String accion) {
        int codigo = switch (accion) {
            case "play", "pause" -> 0xB3;
            case "volup" -> 0xAF;
            case "voldown" -> 0xAE;
            case "nextsong" -> 0xb0;
            case "prevsong" -> 0xB1;
            case "mute" -> 0xAD;
            default -> throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Acción no válida");
        };

        tecla(0, codigo);
        tecla(2, codigo);
    }

    private void tecla(int accion, int codigo) {
        WinUser.INPUT in = new WinUser.INPUT();
        in.type = new WinDef.DWORD(WinUser.INPUT.INPUT_KEYBOARD);
        in.input.setType("ki");
        in.input.ki.wVk = new WinDef.WORD(codigo);
        in.input.ki.dwFlags = new WinDef.DWORD(accion);
        User32.INSTANCE.SendInput(new WinDef.DWORD(1),
                (WinUser.INPUT[]) in.toArray(1), in.size());
    }
}