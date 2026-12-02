package com.example.myapplication;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/**
 * A minimal HTTP/1.1 server for tests: it answers every request with the configured status and
 * body, and remembers the last request. Written with plain sockets because the JDK's own
 * HttpServer is not visible to Android unit tests.
 */
final class TinyHttpServer implements AutoCloseable {
    volatile int status = 200;
    volatile String responseBody = "";
    volatile String lastPath;
    volatile String lastAuthorization;
    volatile String lastApiKey;
    volatile String lastUserAgent;
    volatile String lastBody;

    private final ServerSocket socket;
    private volatile boolean closed;

    TinyHttpServer() throws IOException {
        socket = new ServerSocket(0, 5, InetAddress.getLoopbackAddress());
        Thread thread = new Thread(this::serve, "tiny-http-server");
        thread.setDaemon(true);
        thread.start();
    }

    int port() {
        return socket.getLocalPort();
    }

    private void serve() {
        while (!closed) {
            try (Socket client = socket.accept()) {
                client.setSoTimeout(5_000);
                handle(client);
            } catch (IOException e) {
                if (closed) {
                    return;
                }
            }
        }
    }

    private void handle(Socket client) throws IOException {
        InputStream in = client.getInputStream();
        String requestLine = readLine(in);
        if (requestLine == null) {
            return;
        }
        // "POST /chat/completions HTTP/1.1"
        String[] parts = requestLine.split(" ");
        String path = parts.length > 1 ? parts[1] : "";
        String authorization = null;
        String apiKey = null;
        String userAgent = null;
        int contentLength = 0;
        String line;
        while ((line = readLine(in)) != null && !line.isEmpty()) {
            int colon = line.indexOf(':');
            if (colon < 0) {
                continue;
            }
            String name = line.substring(0, colon).trim().toLowerCase(Locale.ROOT);
            String value = line.substring(colon + 1).trim();
            if (name.equals("authorization")) {
                authorization = value;
            } else if (name.equals("x-api-key")) {
                apiKey = value;
            } else if (name.equals("user-agent")) {
                userAgent = value;
            } else if (name.equals("content-length")) {
                contentLength = Integer.parseInt(value);
            }
        }
        byte[] body = new byte[contentLength];
        int read = 0;
        while (read < contentLength) {
            int count = in.read(body, read, contentLength - read);
            if (count < 0) {
                break;
            }
            read += count;
        }
        lastPath = path;
        lastAuthorization = authorization;
        lastApiKey = apiKey;
        lastUserAgent = userAgent;
        lastBody = new String(body, 0, read, StandardCharsets.UTF_8);

        byte[] payload = responseBody.getBytes(StandardCharsets.UTF_8);
        String head = "HTTP/1.1 " + status + " Test\r\nContent-Type: application/json\r\n"
                + "Content-Length: " + payload.length + "\r\nConnection: close\r\n\r\n";
        OutputStream out = client.getOutputStream();
        out.write(head.getBytes(StandardCharsets.ISO_8859_1));
        out.write(payload);
        out.flush();
    }

    private static String readLine(InputStream in) throws IOException {
        ByteArrayOutputStream line = new ByteArrayOutputStream();
        int value;
        while ((value = in.read()) != -1) {
            if (value == '\n') {
                break;
            }
            if (value != '\r') {
                line.write(value);
            }
        }
        if (value == -1 && line.size() == 0) {
            return null;
        }
        return line.toString(StandardCharsets.ISO_8859_1.name());
    }

    @Override
    public void close() {
        closed = true;
        try {
            socket.close();
        } catch (IOException ignored) {
            // Already closed
        }
    }
}
