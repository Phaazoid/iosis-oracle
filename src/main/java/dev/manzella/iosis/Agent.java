package dev.manzella.iosis;

import com.eclipsesource.json.JsonArray;
import com.eclipsesource.json.JsonObject;
import com.eclipsesource.json.JsonValue;

/**
 * Holds conversation history and runs the agentic tool-use loop:
 *
 *   user message -> API call -> (tool_use? execute tools, append tool_results, repeat) -> final text
 *
 * MAX_TOOL_ROUNDS is a guardrail against runaway tool loops.
 */
public class Agent {

    private static final int MAX_TOOL_ROUNDS = 8;

    private final AnthropicClient client;
    private final Tools tools;
    private final String system;
    private final JsonArray messages = new JsonArray();

    public Agent(AnthropicClient client, Tools tools, String system) {
        this.client = client;
        this.tools = tools;
        this.system = system;
    }

    /** Send one user turn; loops on tool use until the model returns a final text answer. */
    public String ask(String userText) throws Exception {
        messages.add(new JsonObject().add("role", "user").add("content", userText));

        for (int round = 0; round < MAX_TOOL_ROUNDS; round++) {
            JsonObject response = client.sendMessage(system, messages, tools.definitions());
            JsonArray content = response.get("content").asArray();

            // The assistant turn (including its tool_use blocks) joins the history verbatim.
            messages.add(new JsonObject().add("role", "assistant").add("content", content));

            if (!"tool_use".equals(response.getString("stop_reason", ""))) {
                return extractText(content);
            }

            JsonArray results = new JsonArray();
            for (JsonValue v : content) {
                JsonObject block = v.asObject();
                if (!"tool_use".equals(block.getString("type", ""))) {
                    continue;
                }
                Tools.ToolResult result = tools.execute(
                        block.getString("name", ""),
                        block.get("input").asObject());
                JsonObject resultBlock = new JsonObject()
                        .add("type", "tool_result")
                        .add("tool_use_id", block.getString("id", ""))
                        .add("content", result.content());
                if (result.isError()) {
                    resultBlock.add("is_error", true);
                }
                results.add(resultBlock);
            }
            messages.add(new JsonObject().add("role", "user").add("content", results));
        }
        return "[Stopped: exceeded " + MAX_TOOL_ROUNDS + " tool rounds]";
    }

    private static String extractText(JsonArray content) {
        StringBuilder sb = new StringBuilder();
        for (JsonValue v : content) {
            JsonObject block = v.asObject();
            if ("text".equals(block.getString("type", ""))) {
                sb.append(block.getString("text", ""));
            }
        }
        return sb.toString();
    }
}
