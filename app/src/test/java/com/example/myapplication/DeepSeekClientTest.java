package com.example.myapplication;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

/** Runs the client against a small local HTTP server that plays the part of DeepSeek. */
public class DeepSeekClientTest {
    private TinyHttpServer server;

    private static final List<AiMessage> CONVERSATION = Arrays.asList(
            AiMessage.system("You summarize news."),
            AiMessage.user("Give me today's digest."));

    @Before
    public void startServer() throws IOException {
        server = new TinyHttpServer();
    }

    @After
    public void stopServer() {
        server.close();
    }

    private String baseUrl() {
        return "http://127.0.0.1:" + server.port();
    }

    private DeepSeekClient client(String key) {
        return new DeepSeekClient(baseUrl(), key, "deepseek-flash", Runnable::run);
    }

    private static String reply(String content) {
        return "{\"choices\":[{\"index\":0,\"message\":{\"role\":\"assistant\",\"content\":"
                + JSONObject.quote(content) + "},\"finish_reason\":\"stop\"}]}";
    }

    @Test
    public void sendsTheDocumentedRequestAndReturnsTheReply() throws Exception {
        server.responseBody = reply("  - Team wins [1]  ");

        String text = client("test-key").complete(CONVERSATION);

        assertEquals("- Team wins [1]", text);
        assertEquals("/chat/completions", server.lastPath);
        assertEquals("Bearer test-key", server.lastAuthorization);
        JSONObject body = new JSONObject(server.lastBody);
        assertEquals("deepseek-flash", body.getString("model"));
        assertEquals("disabled", body.getJSONObject("thinking").getString("type"));
        assertEquals(false, body.getBoolean("stream"));
        assertEquals("system", body.getJSONArray("messages").getJSONObject(0).getString("role"));
        assertEquals("Give me today's digest.",
                body.getJSONArray("messages").getJSONObject(1).getString("content"));
    }

    @Test
    public void ignoresReasoningContent() throws Exception {
        server.responseBody = "{\"choices\":[{\"message\":{\"role\":\"assistant\","
                + "\"reasoning_content\":\"private thoughts\",\"content\":\"The answer\"}}]}";
        assertEquals("The answer", client("k").complete(CONVERSATION));
    }

    @Test
    public void mapsDocumentedHttpErrorsToKinds() {
        int[] statuses = {401, 402, 429, 500, 503, 400, 422};
        AiException.Kind[] kinds = {AiException.Kind.AUTH, AiException.Kind.BALANCE,
                AiException.Kind.RATE_LIMIT, AiException.Kind.SERVER, AiException.Kind.SERVER,
                AiException.Kind.BAD_REQUEST, AiException.Kind.BAD_REQUEST};
        for (int i = 0; i < statuses.length; i++) {
            server.status = statuses[i];
            server.responseBody = "{\"error\":{\"message\":\"boom " + statuses[i] + "\",\"type\":\"x\"}}";
            try {
                client("k").complete(CONVERSATION);
                fail("Expected an error for HTTP " + statuses[i]);
            } catch (AiException e) {
                assertEquals("HTTP " + statuses[i], kinds[i], e.kind);
                assertEquals("boom " + statuses[i], e.getMessage());
            }
        }
    }

    @Test
    public void anErrorWithoutABodyStillNamesTheStatus() {
        server.status = 503;
        server.responseBody = "";
        try {
            client("k").complete(CONVERSATION);
            fail();
        } catch (AiException e) {
            assertEquals(AiException.Kind.SERVER, e.kind);
            assertEquals("HTTP 503", e.getMessage());
        }
    }

    @Test
    public void unexpectedRepliesAreReported() {
        String[] bodies = {"not json", "{}", "{\"choices\":[]}", reply("   ")};
        for (String body : bodies) {
            server.responseBody = body;
            try {
                client("k").complete(CONVERSATION);
                fail("Expected BAD_RESPONSE for " + body);
            } catch (AiException e) {
                assertEquals(body, AiException.Kind.BAD_RESPONSE, e.kind);
            }
        }
    }

    @Test
    public void anUnreachableServerIsANetworkError() {
        server.close();
        try {
            client("k").complete(CONVERSATION);
            fail();
        } catch (AiException e) {
            assertEquals(AiException.Kind.NETWORK, e.kind);
        }
    }

    @Test
    public void withoutAKeyNothingIsSent() {
        DeepSeekClient client = client("  ");
        AtomicReference<AiException> error = new AtomicReference<>();
        client.chat(CONVERSATION, new AiClient.Callback() {
            @Override
            public void onReply(String text) {
                fail("No reply expected");
            }

            @Override
            public void onError(AiException e) {
                error.set(e);
            }
        });
        assertTrue(!client.isConfigured());
        assertEquals(AiException.Kind.NOT_CONFIGURED, error.get().kind);
        assertNull(server.lastPath);
    }

    @Test
    public void chatDeliversTheReplyThroughTheCallback() {
        server.responseBody = reply("Hello");
        AtomicReference<String> text = new AtomicReference<>();
        client("k").chat(CONVERSATION, new AiClient.Callback() {
            @Override
            public void onReply(String reply) {
                text.set(reply);
            }

            @Override
            public void onError(AiException e) {
                fail(e.getMessage());
            }
        });
        assertEquals("Hello", text.get());
    }

    @Test
    public void blankSettingsFallBackToTheDefaultsAndTrailingSlashesAreIgnored() throws Exception {
        server.responseBody = reply("ok");
        DeepSeekClient client = new DeepSeekClient(baseUrl() + "//", " key ", " ", Runnable::run);
        assertEquals("ok", client.complete(CONVERSATION));
        assertEquals("/chat/completions", server.lastPath);
        assertEquals("Bearer key", server.lastAuthorization);
        assertEquals(DeepSeekClient.DEFAULT_MODEL, new JSONObject(server.lastBody).getString("model"));
    }
}
