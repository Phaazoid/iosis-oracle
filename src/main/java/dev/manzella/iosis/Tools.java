package dev.manzella.iosis;

import com.eclipsesource.json.JsonArray;
import com.eclipsesource.json.JsonObject;
import com.eclipsesource.json.WriterConfig;

/**
 * Defines the tools exposed to Claude (as JSON Schema) and executes them.
 *
 * Guardrails, deliberately mirroring production LLM-integration practice:
 *  - execute() never throws: failures return an is_error tool_result the model can recover from
 *  - tool output is truncated to a hard cap so a data file can't blow up the context window
 *  - unknown-unit errors include the valid unit index so the model can self-correct in one round
 */
public class Tools {

    private static final int MAX_RESULT_CHARS = 4000;

    private final GameData data;

    public Tools(GameData data) {
        this.data = data;
    }

    /** The `tools` array sent with every API request. */
    public JsonArray definitions() {
        JsonArray tools = new JsonArray();

        tools.add(tool(
                "list_units",
                "List every unit in the Iosis game data with its id, name, and innate abilities. "
                        + "Use this first when unsure which units exist.",
                new JsonObject().add("type", "object").add("properties", new JsonObject())));

        JsonObject getUnitProps = new JsonObject()
                .add("unit", new JsonObject()
                        .add("type", "string")
                        .add("description", "The unit's id or name, e.g. 'aster'"));
        tools.add(tool(
                "get_unit",
                "Return the full stat block (MHP/STR/LDR/WIL/DEX/PER), innate abilities, "
                        + "and elemental aura for a single unit, as JSON.",
                schema(getUnitProps, "unit")));

        JsonObject compareProps = new JsonObject()
                .add("unit_a", new JsonObject().add("type", "string")
                        .add("description", "First unit id or name"))
                .add("unit_b", new JsonObject().add("type", "string")
                        .add("description", "Second unit id or name"));
        tools.add(tool(
                "compare_units",
                "Return the full stat blocks of two units so they can be compared.",
                schema(compareProps, "unit_a", "unit_b")));

        return tools;
    }

    /** Execute a tool call by name. Never throws; errors become is_error results. */
    public ToolResult execute(String name, JsonObject input) {
        try {
            String out = switch (name) {
                case "list_units" -> data.unitIndex();
                case "get_unit" -> lookup(input.getString("unit", ""));
                case "compare_units" -> "UNIT A:\n" + lookup(input.getString("unit_a", ""))
                        + "\n\nUNIT B:\n" + lookup(input.getString("unit_b", ""));
                default -> throw new IllegalArgumentException("Unknown tool: " + name);
            };
            return new ToolResult(truncate(out), false);
        } catch (Exception e) {
            return new ToolResult("ERROR: " + e.getMessage(), true);
        }
    }

    private String lookup(String idOrName) {
        JsonObject unit = data.findUnit(idOrName);
        if (unit == null) {
            throw new IllegalArgumentException(
                    "No unit '" + idOrName + "'. Available units:\n" + data.unitIndex());
        }
        return unit.toString(WriterConfig.PRETTY_PRINT);
    }

    private static String truncate(String s) {
        return s.length() <= MAX_RESULT_CHARS
                ? s
                : s.substring(0, MAX_RESULT_CHARS) + "\n[truncated]";
    }

    private static JsonObject schema(JsonObject properties, String... required) {
        JsonArray req = new JsonArray();
        for (String r : required) {
            req.add(r);
        }
        return new JsonObject()
                .add("type", "object")
                .add("properties", properties)
                .add("required", req);
    }

    private static JsonObject tool(String name, String description, JsonObject inputSchema) {
        return new JsonObject()
                .add("name", name)
                .add("description", description)
                .add("input_schema", inputSchema);
    }

    /** Outcome of a tool execution, mapped onto the API's tool_result block. */
    public record ToolResult(String content, boolean isError) {}
}
