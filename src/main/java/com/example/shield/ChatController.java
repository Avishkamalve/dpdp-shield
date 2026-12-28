package com.example.shield;

import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClient;

@RestController
public class ChatController {
    private final RedactController guard;
    private final String llmUrl;

    public ChatController(RedactController guard, @Value("${llm.url:}") String llmUrl) {
        this.guard = guard;
        this.llmUrl = llmUrl;
    }

    @PostMapping("/chat")
    public Map<String, String> chat(@RequestParam("userId") String userId, @RequestBody String text) {
        // Checks consent (403 if none) and masks. Nothing is sent if this fails.
        String safe = guard.redact(userId, text);
        return Map.of("sentToModel", safe, "reply", ask(safe));
    }

    private String ask(String prompt) {
        if (llmUrl.isBlank())
            return "(stand-in model) I received: " + prompt;
        Map<?, ?> result = RestClient.create().post().uri(llmUrl)
                .body(Map.of("model", "llama3.2", "prompt", prompt, "stream", false))
                .retrieve().body(Map.class);
        return String.valueOf(result.get("response"));
    }
}
