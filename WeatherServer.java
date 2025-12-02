package backend;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public class WeatherServer {

    public static void main(String[] args) throws IOException {
        int port = 8080;
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);

        server.createContext("/", new HtmlHandler());
        server.createContext("/api/weather", new WeatherApiHandler());

        server.setExecutor(null);
        System.out.println("WeatherServer running at http://localhost:" + port);
        server.start();
    }

    static class HtmlHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
                exchange.sendResponseHeaders(405, -1);
                return;
            }

            Path htmlPath = Path.of("frontend", "index.html");
            byte[] body;
            if (Files.exists(htmlPath)) {
                body = Files.readAllBytes(htmlPath);
            } else {
                String fallback = "<!doctype html><html><body><h1>Weather UI not found</h1></body></html>";
                body = fallback.getBytes(StandardCharsets.UTF_8);
            }

            exchange.getResponseHeaders().add("Content-Type", "text/html; charset=utf-8");
            exchange.sendResponseHeaders(200, body.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(body);
            }
        }
    }

    static class WeatherApiHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
                exchange.sendResponseHeaders(405, -1);
                return;
            }

            try {
                ProcessBuilder pb = new ProcessBuilder("./weather_engine");
                pb.redirectErrorStream(true);
                Process process = pb.start();

                String json;
                try (InputStream is = process.getInputStream()) {
                    json = new String(is.readAllBytes(), StandardCharsets.UTF_8);
                }

                int exitCode;
                try {
                    exitCode = process.waitFor();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new IOException("Interrupted waiting for weather_engine", e);
                }

                if (exitCode != 0 || json.isBlank()) {
                    String errorBody = "{\"error\":\"weather engine failed\"}";
                    byte[] bytes = errorBody.getBytes(StandardCharsets.UTF_8);
                    exchange.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
                    exchange.sendResponseHeaders(500, bytes.length);
                    try (OutputStream os = exchange.getResponseBody()) {
                        os.write(bytes);
                    }
                    return;
                }

                byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
                exchange.sendResponseHeaders(200, bytes.length);
                try (OutputStream os = exchange.getResponseBody()) {
                    os.write(bytes);
                }
            } catch (IOException e) {
                String errorBody = "{\"error\":\"" + escapeJson(e.getMessage()) + "\"}";
                byte[] bytes = errorBody.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
                exchange.sendResponseHeaders(500, bytes.length);
                try (OutputStream os = exchange.getResponseBody()) {
                    os.write(bytes);
                }
            }
        }

        private static String escapeJson(String input) {
            if (input == null) {
                return "";
            }
            StringBuilder sb = new StringBuilder(input.length());
            for (char c : input.toCharArray()) {
                switch (c) {
                    case '\"':
                        sb.append("\\\"");
                        break;
                    case '\\':
                        sb.append("\\\\");
                        break;
                    case '\n':
                        sb.append("\\n");
                        break;
                    case '\r':
                        sb.append("\\r");
                        break;
                    case '\t':
                        sb.append("\\t");
                        break;
                    default:
                        sb.append(c);
                }
            }
            return sb.toString();
        }
    }
}


