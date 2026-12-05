import java.io.*;
import java.net.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Properties;
import java.util.concurrent.*;

public class TcpMonitorService {
    private static volatile boolean running = true;
    private static ServerSocket serverSocket;
    private static PrintWriter logWriter;
    private static final DateTimeFormatter dtf = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public static void main(String[] args) {
        String configPath = args.length > 0 ? args[0] : "/etc/tcp-monitor/config.properties";
        Properties props = new Properties();

        try (FileInputStream fis = new FileInputStream(configPath)) {
            props.load(fis);
        } catch (IOException e) {
            System.err.println("Error cargando configuracion: " + e.getMessage());
            System.exit(1);
        }

        int port = Integer.parseInt(props.getProperty("server.port", "9090"));
        String logFile = props.getProperty("log.file", "/var/log/tcp-monitor/service.log");

        try {
            logWriter = new PrintWriter(new FileWriter(logFile, true), true);
        } catch (IOException e) {
            System.err.println("No se pudo abrir el archivo de log: " + e.getMessage());
            System.exit(1);
        }

        ExecutorService threadPool = Executors.newCachedThreadPool();

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            log("SENAL RECIBIDA (SIGTERM/SIGINT): Iniciando apagado controlado...");
            running = false;
            try {
                if (serverSocket != null && !serverSocket.isClosed()) {
                    serverSocket.close();
                }
                threadPool.shutdown();
                if (!threadPool.awaitTermination(5, TimeUnit.SECONDS)) {
                    threadPool.shutdownNow();
                }
                log("Servicio detenido correctamente. Sockets y hilos liberados.");
            } catch (Exception e) {
                log("ERROR durante el apagado: " + e.getMessage());
            } finally {
                if (logWriter != null) logWriter.close();
            }
        }));

        try {
            serverSocket = new ServerSocket(port);
            log("Servicio TCP iniciado en puerto " + port + " (PID: " + ProcessHandle.current().pid() + ")");

            while (running) {
                try {
                    Socket clientSocket = serverSocket.accept();
                    threadPool.submit(() -> handleClient(clientSocket));
                } catch (SocketException se) {
                    if (!running) break;
                    log("ERROR de socket: " + se.getMessage());
                }
            }
        } catch (IOException e) {
            log("ERROR CRITICO al iniciar en puerto " + port + ": " + e.getMessage());
            System.exit(1);
        }
    }

    private static void handleClient(Socket client) {
        String clientIp = client.getInetAddress().getHostAddress();
        int clientPort = client.getPort();
        log("CONEXION ACEPTADA desde " + clientIp + ":" + clientPort);

        try (
            BufferedReader in = new BufferedReader(new InputStreamReader(client.getInputStream()));
            PrintWriter out = new PrintWriter(client.getOutputStream(), true)
        ) {
            out.println("Conectado a 10161793-Belliard (PUCMM ICC-331). Escriba 'EXIT' para salir.");
            String line;
            while ((line = in.readLine()) != null) {
                if ("EXIT".equalsIgnoreCase(line.trim())) {
                    out.println("Desconectando...");
                    break;
                }
                log("DATOS RECIBIDOS de " + clientIp + " -> " + line);
                out.println("ACK: " + line);
            }
        } catch (IOException e) {
            log("ERROR DE CONEXION con " + clientIp + ": " + e.getMessage());
        } finally {
            try {
                client.close();
                log("CONEXION CERRADA con " + clientIp + ":" + clientPort);
            } catch (IOException ignored) {}
        }
    }

    private static synchronized void log(String message) {
        String entry = "[" + LocalDateTime.now().format(dtf) + "] " + message;
        System.out.println(entry);
        if (logWriter != null) logWriter.println(entry);
    }
}
