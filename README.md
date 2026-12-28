# MandoRemoto

Aplicación web sencilla para controlar la reproducción multimedia de un PC con Windows desde el navegador del móvil.

## ¿Cómo funciona?

1. La aplicación inicia un servidor web en el PC.
2. El móvil abre la página desde la misma red Wi-Fi.
3. Al pulsar los botones de la web, la página envía una petición al PC.
4. El programa usa JNA y la API de Windows para simular las teclas multimedia.

## Tecnologías

- Java 21
- Spring Boot 4.2.1
- Spring Web MVC
- JNA 5.17.0
- Maven

## Requisitos

- Windows
- JDK 21
- IntelliJ IDEA o Maven

## Ejecutar el proyecto

Abre el proyecto en IntelliJ IDEA usando y ejecuta la clase:

```text
mando.Main
```

El servidor inicia en el puerto 8080. En el PC, abre:

```text
http://localhost:8080
```

En el móvil, conectado a la misma red Wi-Fi, abre:
```text
http://IP-DEL-PC:8080
```
<sub>Si no abre, revisa el firewall de Windows.</sub>
