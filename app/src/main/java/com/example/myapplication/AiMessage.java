package com.example.myapplication;

/** One message in a chat-completions style conversation. */
final class AiMessage {
    static final String SYSTEM = "system";
    static final String USER = "user";
    static final String ASSISTANT = "assistant";

    final String role;
    final String content;

    private AiMessage(String role, String content) {
        this.role = role;
        this.content = content;
    }

    static AiMessage system(String content) {
        return new AiMessage(SYSTEM, content);
    }

    static AiMessage user(String content) {
        return new AiMessage(USER, content);
    }

    static AiMessage assistant(String content) {
        return new AiMessage(ASSISTANT, content);
    }
}
