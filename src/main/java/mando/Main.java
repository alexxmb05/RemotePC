package mando;

import com.sun.jna.platform.win32.*;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.io.IOException;
import java.util.concurrent.TimeUnit;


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

    @PostMapping("/api/brillo/{direccion}")
    public synchronized void cambiarBrillo(
            @PathVariable("direccion") String direccion) {

        int cambio = switch (direccion) {
            case "subir" -> 10;
            case "bajar" -> -10;
            default -> throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Dirección inválida");
        };

        String script = """
        $ErrorActionPreference = 'Stop'
        $ProgressPreference = 'SilentlyContinue'
        $delta = %d

        $monitor = Get-CimInstance -Namespace root/WMI -ClassName WmiMonitorBrightness |
            Where-Object { $_.Active } |
            Select-Object -First 1

        if ($null -eq $monitor) {
            throw 'Pantalla no compatible con WMI'
        }

        $metodo = Get-CimInstance -Namespace root/WMI -ClassName WmiMonitorBrightnessMethods |
            Where-Object { $_.InstanceName -eq $monitor.InstanceName } |
            Select-Object -First 1

        if ($null -eq $metodo) {
            throw 'No se encontró el método de brillo'
        }

        $actual = [int]$monitor.CurrentBrightness
        $objetivo = [Math]::Max(10, [Math]::Min(100, $actual + $delta))

        $niveles = @($monitor.Level | Where-Object {
            [int]$_ -ge 10 -and
            (($delta -gt 0 -and [int]$_ -gt $actual) -or
             ($delta -lt 0 -and [int]$_ -lt $actual))
        })

        if ($niveles.Count -eq 0) { Write-Output ("BRIGHTNESS:" + $actual); exit 0 }

        $nivel = $niveles |
            Sort-Object { [Math]::Abs([int]$_ - $objetivo) } |
            Select-Object -First 1

        $errorCambio = $null
        try {
            $resultado = Invoke-CimMethod -InputObject $metodo -MethodName WmiSetBrightness -Arguments @{
                Timeout = [uint32]0
                Brightness = [byte]$nivel
            }
            if ($resultado.ReturnValue -ne 0) {
                $errorCambio = "WMI devolvió $($resultado.ReturnValue)"
            }
        } catch {
            $errorCambio = $_.Exception.Message
        }

        $confirmado = $null
        for ($intento = 0; $intento -lt 12; $intento++) {
            Start-Sleep -Milliseconds 250
            try {
                $lectura = Get-CimInstance -Namespace root/WMI -ClassName WmiMonitorBrightness |
                    Where-Object { $_.InstanceName -eq $monitor.InstanceName } |
                    Select-Object -First 1
                if ($null -ne $lectura) {
                    $leido = [int]$lectura.CurrentBrightness
                    if (($delta -gt 0 -and $leido -gt $actual) -or
                        ($delta -lt 0 -and $leido -lt $actual)) {
                        $confirmado = $leido
                        break
                    }
                }
            } catch {
                $errorCambio = $_.Exception.Message
            }
        }

        if ($null -eq $confirmado) {
            throw "No se pudo confirmar el brillo. $errorCambio"
        }
        Write-Output ("BRIGHTNESS:" + $confirmado)
        exit 0
        """.formatted(cambio);

        try {
            String comandoCodificado = java.util.Base64.getEncoder().encodeToString(
                    script.getBytes(java.nio.charset.StandardCharsets.UTF_16LE));
            Process proceso = new ProcessBuilder(
                    "powershell.exe", "-NoProfile", "-NonInteractive",
                    "-EncodedCommand", comandoCodificado
            )
                    .redirectError(ProcessBuilder.Redirect.INHERIT)
                    .start();

            if (!proceso.waitFor(20, TimeUnit.SECONDS)) {
                proceso.destroyForcibly();
                throw new IOException("Tiempo agotado");
            }

            if (proceso.exitValue() != 0) {
                throw new IOException("No se pudo cambiar el brillo");
            }

            String salida = new String(proceso.getInputStream().readAllBytes(),
                    java.nio.charset.StandardCharsets.US_ASCII).trim();
            if (!salida.matches("BRIGHTNESS:[0-9]{1,3}")) {
                throw new IOException("Respuesta de brillo inválida");
            }


        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE, "Consulta interrumpida");
        } catch (IOException e) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE, "No se pudo cambiar el brillo");
        }
    }

    public record EstadoReproduccion(String estado) {}

    @org.springframework.web.bind.annotation.GetMapping("/api/estado-reproduccion")
    public EstadoReproduccion estadoReproduccion() {
        String script = """
                $ErrorActionPreference = 'Stop'
                $ProgressPreference = 'SilentlyContinue'
                try {
                    Add-Type -AssemblyName System.Runtime.WindowsRuntime
                    $tipo = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager, Windows.Media.Control, ContentType=WindowsRuntime]
                    $asTask = [System.WindowsRuntimeSystemExtensions].GetMethods() |
                        Where-Object {
                            $_.Name -eq 'AsTask' -and
                            $_.GetParameters().Count -eq 1 -and
                            $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1'
                        } | Select-Object -First 1
                    if ($null -eq $asTask) { throw 'AsTask no disponible' }
                    $operacion = $tipo::RequestAsync()
                    $tarea = $asTask.MakeGenericMethod($tipo).Invoke($null, @($operacion))
                    if (-not $tarea.Wait(5000)) { throw 'Tiempo agotado' }
                    $sesion = $tarea.Result.GetCurrentSession()
                    $estado = 'desconocido'
                    if ($null -ne $sesion) {
                        $estado = switch ($sesion.GetPlaybackInfo().PlaybackStatus.ToString()) {
                            'Playing' { 'reproduciendo' }
                            'Paused'  { 'pausa' }
                            'Stopped' { 'detenido' }
                            default   { 'desconocido' }
                        }
                    }
                    [Console]::WriteLine($estado)
                } catch {
                    [Console]::WriteLine('desconocido')
                }
                """;

        try {
            String comando = java.util.Base64.getEncoder().encodeToString(
                    script.getBytes(java.nio.charset.StandardCharsets.UTF_16LE));
            Process proceso = new ProcessBuilder("powershell.exe", "-NoProfile",
                    "-NonInteractive", "-EncodedCommand", comando)
                    .redirectError(ProcessBuilder.Redirect.DISCARD)
                    .start();
            if (!proceso.waitFor(10, TimeUnit.SECONDS)) {
                proceso.destroyForcibly();
                return new EstadoReproduccion("desconocido");
            }
            String estado = new String(proceso.getInputStream().readAllBytes(),
                    java.nio.charset.StandardCharsets.US_ASCII).trim();
            if (proceso.exitValue() != 0 || !java.util.Set.of(
                    "reproduciendo", "pausa", "detenido").contains(estado)) {
                estado = "desconocido";
            }
            return new EstadoReproduccion(estado);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new EstadoReproduccion("desconocido");
        } catch (IOException e) {
            return new EstadoReproduccion("desconocido");
        }
    }

}
