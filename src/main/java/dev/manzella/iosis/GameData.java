package dev.manzella.iosis;

import com.eclipsesource.json.Json;
import com.eclipsesource.json.JsonArray;
import com.eclipsesource.json.JsonObject;
import com.eclipsesource.json.JsonValue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Loads Iosis game data from a JSON file and answers lookups against it. */
public class GameData {

    private final JsonObject root;

    public GameData(Path file) throws IOException {
        root = Json.parse(Files.readString(file)).asObject();
    }

    public JsonArray units() {
        return root.get("units").asArray();
    }

    /** Case-insensitive lookup by unit id or display name; null if absent. */
    public JsonObject findUnit(String idOrName) {
        for (JsonValue v : units()) {
            JsonObject u = v.asObject();
            if (u.getString("id", "").equalsIgnoreCase(idOrName)
                    || u.getString("name", "").equalsIgnoreCase(idOrName)) {
                return u;
            }
        }
        return null;
    }

    /** One-line-per-unit index used by list_units and by "not found" errors. */
    public String unitIndex() {
        StringBuilder sb = new StringBuilder();
        for (JsonValue v : units()) {
            JsonObject u = v.asObject();
            sb.append(u.getString("id", "?"))
              .append(" \u2014 ").append(u.getString("name", "?"));
            JsonValue abilitiesField = u.get("innate_abilities");
            JsonArray abilities = abilitiesField != null ? abilitiesField.asArray() : new JsonArray();
            if (!abilities.isEmpty()) {
                sb.append(" (").append(abilities).append(")");
            }
            sb.append("\n");
        }
        return sb.toString();
    }
}
