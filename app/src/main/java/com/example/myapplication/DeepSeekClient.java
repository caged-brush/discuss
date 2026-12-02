package com.example.myapplication;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Talks to DeepSeek's chat completions API (OpenAI compatible).
 *
 * <p>The key, address and model come from local.properties through BuildConfig, so nothing
 * secret is committed. Note that anything compiled into an APK can be extracted from it; a
 * production app should send these requests through its own backend instead.
 */
final class DeepSeekClient implements AiClient {
    static final String DEFAULT_BASE_URL = "https://api.deepseek.com";
    static final String DEFAULT_MODEL = "deepseek-flash";

    private static final int CONNECT_TIMEOUT_MS = 15_000;
    private static final int READ_TIMEOUT_MS = 90_000;
    private static final int MAX_RESPONSE_BYTES = 2 * 1024 * 1024;
    private static final int MAX_DETAIL_CHARS = 200;

    private static final ExecutorService NETWORK = Executors.newFixedThreadPool(2, runnable -> {
        Thread thread = new Thread(runnable, "deepseek");
        thread.setDaemon(true);
        return thread;
    });

    private final String baseUrl;
    private final String apiKey;
    private final String model;
    private final Executor executor;

    DeepSeekClient(String baseUrl, String apiKey, String model, Executor executor) {
        String trimmedUrl = baseUrl == null ? "" : baseUrl.trim();
        this.baseUrl = (trimmedUrl.isEmpty() ? DEFAULT_BASE_URL : trimmedUrl).replaceAll("/+$", "");
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        String trimmedModel = model == null ? "" : model.trim();
        this.model = trimmedModel.isEmpty() ? DEFAULT_MODEL : trimmedModel;
        this.executor = executor;
    }

    /** The client configured by local.properties (see README). */
    static DeepSeekClient fromBuildConfig() {
        return new DeepSeekClient(BuildConfig.DEEPSEEK_BASE_URL, BuildConfig.DEEPSEEK_API_KEY,
                BuildConfig.DEEPSEEK_MODEL, NETWORK);
    }

    @Override
    public boolean isConfigured() {
        return !apiKey.isEmpty();
    }

    @Override
    public void chat(List<AiMessage> messages, Callback callback) {
        if (!isConfigured()) {
            callback.onError(new AiException(AiException.Kind.NOT_CONFIGURED,
                    "No DeepSeek API key is set"));
            return;
        }
        executor.execute(() -> {
            String reply;
            try {
                reply = complete(messages);
            } catch (AiException e) {
                callback.onError(e);
                return;
            }
            callback.onReply(reply);
        });
    }

    /** Blocking request; call from a background thread. */
    String complete(List<AiMessage> messages) throws AiException {
        String body;
        try {
            body = buildRequestBody(model, messages);
        } catch (JSONException e) {
            throw new AiException(AiException.Kind.BAD_REQUEST, "Could not build the request", e);
        }

        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(baseUrl + "/chat/completions").openConnection();
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
            connection.setReadTimeout(READ_TIMEOUT_MS);
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json");
            connection.setRequestProperty("Accept", "application/json");
            connection.setRequestProperty("Authorization", "Bearer " + apiKey);
            try (OutputStream out = connection.getOutputStream()) {
                out.write(body.getBytes(StandardCharsets.UTF_8));
            }

            int status = connection.getResponseCode();
            InputStream stream = status >= 400 ? connection.getErrorStream() : connection.getInputStream();
            String response = stream == null ? "" : readAll(stream);
            if (status >= 400) {
                throw errorFor(status, response);
            }
            return parseReply(response);
        } catch (IOException e) {
            throw new AiException(AiException.Kind.NETWORK, "Network error: " + e.getMessage(), e);
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private static String readAll(InputStream stream) throws IOException {
        try (InputStream in = stream) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int read;
            while ((read = in.read(buffer)) != -1) {
                out.write(buffer, 0, read);
                if (out.size() > MAX_RESPONSE_BYTES) {
                    throw new IOException("Response too large");
                }
            }
            return out.toString(StandardCharsets.UTF_8.name());
        }
    }

    /**
     * The JSON sent to /chat/completions. Thinking is switched off on purpose: DeepSeek turns
     * it on by default, which is slow and costly for a short news summary.
     */
    static String buildRequestBody(String model, List<AiMessage> messages) throws JSONException {
        JSONArray array = new JSONArray();
        for (AiMessage message : messages) {
            array.put(new JSONObject().put("role", message.role).put("content", message.content));
        }
        return new JSONObject()
                .put("model", model)
                .put("messages", array)
                .put("thinking", new JSONObject().put("type", "disabled"))
                .put("stream", false)
                .put("temperature", 0.3)
                .put("max_tokens", 1200)
                .toString();
    }

    /** The assistant's text from a successful response. */
    static String parseReply(String body) throws AiException {
        try {
            JSONArray choices = new JSONObject(body).getJSONArray("choices");
            String content = choices.getJSONObject(0).getJSONObject("message").optString("content", "");
            if (content.trim().isEmpty()) {
                throw new AiException(AiException.Kind.BAD_RESPONSE, "The reply was empty");
            }
            return content.trim();
        } catch (JSONException e) {
            throw new AiException(AiException.Kind.BAD_RESPONSE, "Unexpected reply format", e);
        }
    }

    /** Maps DeepSeek's documented HTTP error codes to something the UI can explain. */
    static AiException errorFor(int status, String body) {
        String detail = errorDetail(body);
        AiException.Kind kind;
        if (status == 401) {
            kind = AiException.Kind.AUTH;
        } else if (status == 402) {
            kind = AiException.Kind.BALANCE;
        } else if (status == 429) {
            kind = AiException.Kind.RATE_LIMIT;
        } else if (status >= 500) {
            kind = AiException.Kind.SERVER;
        } else {
            kind = AiException.Kind.BAD_REQUEST;
        }
        return new AiException(kind, detail.isEmpty() ? "HTTP " + status : detail);
    }

    private static String errorDetail(String body) {
        try {
            String message = new JSONObject(body).getJSONObject("error").optString("message", "");
            return message.length() > MAX_DETAIL_CHARS ? message.substring(0, MAX_DETAIL_CHARS) : message;
        } catch (JSONException e) {
            return "";
        }
    }
}
