package com.mygdx.game;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.Map;

/**
 * Charge les clés API depuis api.cfg (à la racine du projet, non versionné)
 * ou, à défaut, depuis les variables d'environnement.
 */
public final class ApiConfig {

    private static final Map<String, String> VALUES = new HashMap<>();

    static {
        Path cfg = Paths.get("api.cfg");
        if (Files.exists(cfg)) {
            try {
                for (String line : Files.readAllLines(cfg)) {
                    String trimmed = line.trim();
                    if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                        continue;
                    }
                    int eq = trimmed.indexOf('=');
                    if (eq > 0) {
                        VALUES.put(trimmed.substring(0, eq).trim(), trimmed.substring(eq + 1).trim());
                    }
                }
            } catch (IOException ignored) {
                // On retombera sur les variables d'environnement.
            }
        }
    }

    private ApiConfig() {
    }

    public static String get(String key) {
        String value = VALUES.get(key);
        if (value == null || value.isBlank()) {
            value = System.getenv(key);
        }
        return value;
    }
}
