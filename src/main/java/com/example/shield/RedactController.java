package com.example.shield;

import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class RedactController {
    private final JdbcTemplate db;

    public RedactController(JdbcTemplate db) {
        this.db = db;
    }

    @PostMapping("/redact")
    public String redact(@RequestParam("userId") String userId, @RequestBody String text) {
        List<Boolean> latest = db.queryForList(
                "SELECT granted FROM consent_log WHERE user_id = ? AND purpose = 'ai_processing' "
                        + "ORDER BY id DESC LIMIT 1", Boolean.class, userId);
        if (latest.isEmpty() || !latest.get(0))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No consent");
        return DpdpShield.redact(text);
    }
}