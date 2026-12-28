package mando;

import com.sun.jna.platform.win32.*;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@SpringBootApplication
@RestController
public class Main {
    public static void main(String[] args) {
        SpringApplication.run(Main.class, args);
    }

    @PostMapping("/api/play")
    public void playPause() {
        teclaPlayPause(0, 0xB3);
        teclaPlayPause(2, 0xB3);
    }

    @PostMapping("/api/voldown")
    public void bajarVolumen() {
        teclaBajarVolumen(0, 0xAE);
        teclaBajarVolumen(2,0xAE);
    }

    @PostMapping("/api/volup")
    public void subirvolumen() {
        teclaSubirVolumen(0, 0xAF);
        teclaSubirVolumen(2, 0xAF);
    }

    private void teclaPlayPause(int accion, int codigo) {
        WinUser.INPUT in = new WinUser.INPUT();
        in.type = new WinDef.DWORD(WinUser.INPUT.INPUT_KEYBOARD);
        in.input.setType("ki");
        in.input.ki.wVk = new WinDef.WORD(codigo);
        in.input.ki.dwFlags = new WinDef.DWORD(accion);
        User32.INSTANCE.SendInput(new WinDef.DWORD(1),
                (WinUser.INPUT[]) in.toArray(1), in.size());
    }

    private void teclaBajarVolumen(int action, int codigo) {
        WinUser.INPUT in = new WinUser.INPUT();
        in.type = new WinDef.DWORD(WinUser.INPUT.INPUT_KEYBOARD);
        in.input.setType("ki");
        in.input.ki.wVk = new WinDef.WORD(codigo);
        in.input.ki.dwFlags = new WinDef.DWORD(action);
        User32.INSTANCE.SendInput(new WinDef.DWORD(1),
                (WinUser.INPUT[]) in.toArray(1), in.size());
    }

    private void teclaSubirVolumen(int action, int codigo) {
        WinUser.INPUT in = new WinUser.INPUT();
        in.type = new WinDef.DWORD(WinUser.INPUT.INPUT_KEYBOARD);
        in.input.setType("ki");
        in.input.ki.wVk = new WinDef.WORD(codigo);
        in.input.ki.dwFlags = new WinDef.DWORD(action);
        User32.INSTANCE.SendInput(new WinDef.DWORD(1),
                (WinUser.INPUT[]) in.toArray(1), in.size());
    }
}