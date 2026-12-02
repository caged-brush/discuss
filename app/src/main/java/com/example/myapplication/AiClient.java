package com.example.myapplication;

import java.util.List;

/** A chat-completions style AI service. DeepSeek is the first implementation. */
interface AiClient {
    interface Callback {
        /** Called on a background thread. */
        void onReply(String text);

        /** Called on a background thread. */
        void onError(AiException error);
    }

    /** False when the service cannot be used yet, for example because no key was set. */
    boolean isConfigured();

    /** Sends the whole conversation and delivers the assistant's next message asynchronously. */
    void chat(List<AiMessage> messages, Callback callback);
}
