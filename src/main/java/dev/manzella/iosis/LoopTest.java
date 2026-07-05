package dev.manzella.iosis;

import com.eclipsesource.json.Json;
import com.eclipsesource.json.JsonArray;
import com.eclipsesource.json.JsonObject;

import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * Offline verification of the agent loop against a mocked transport: no network,
 * no API key. Run from the project root:
 *
 *   java -cp <classes> dev.manzella.iosis.LoopTest
 *
 * TODO(Daniel): migrate these to JUnit 5 once Maven is wired to a test runner.
 */
public class LoopTest {

    /** Canned-response transport that also records every request body for assertions. */
    static class MockTransport implements AnthropicClient.Transport {
        final Deque<String> responses = new ArrayDeque<>();
        final List<String> requests = new ArrayList<>();

        @Override
        public String post(String body) {
            requests.add(body);
            return responses.pop();
        }
    }

    public static void main(String[] args) throws Exception {
        GameData data = new GameData(Path.of("data/units.json"));
        Tools tools = new Tools(data);

        // --- Scenario 1: happy path. Model requests get_unit("aster"), then answers. ---
        MockTransport mock = new MockTransport();
        mock.responses.add(new JsonObject()
                .add("stop_reason", "tool_use")
                .add("content", new JsonArray()
                        .add(new JsonObject().add("type", "text").add("text", "Let me look that up."))
                        .add(new JsonObject()
                                .add("type", "tool_use")
                                .add("id", "toolu_1")
                                .add("name", "get_unit")
                                .add("input", new JsonObject().add("unit", "aster"))))
                .toString());
        mock.responses.add(new JsonObject()
                .add("stop_reason", "end_turn")
                .add("content", new JsonArray()
                        .add(new JsonObject().add("type", "text").add("text", "Aster is a scout with 6 move.")))
                .toString());

        Agent agent = new Agent(new AnthropicClient(mock, "test-model"), tools, "test system");
        String answer = agent.ask("How fast is Aster?");

        check(answer.contains("Aster is a scout"), "final text returned to caller");
        check(mock.requests.size() == 2, "exactly two API calls made");

        JsonObject secondRequest = Json.parse(mock.requests.get(1)).asObject();
        JsonArray history = secondRequest.get("messages").asArray();
        check(history.size() == 3, "history is user, assistant, tool_result");

        JsonObject toolResult = history.get(2).asObject()
                .get("content").asArray().get(0).asObject();
        check("tool_result".equals(toolResult.getString("type", "")), "tool_result block present");
        check("toolu_1".equals(toolResult.getString("tool_use_id", "")), "tool_use_id echoed back");
        check(toolResult.getString("content", "").contains("\"aster\""), "result carries the unit JSON");

        // --- Scenario 2: error path. Unknown unit becomes is_error, not a crash. ---
        MockTransport mock2 = new MockTransport();
        mock2.responses.add(new JsonObject()
                .add("stop_reason", "tool_use")
                .add("content", new JsonArray()
                        .add(new JsonObject()
                                .add("type", "tool_use")
                                .add("id", "toolu_2")
                                .add("name", "get_unit")
                                .add("input", new JsonObject().add("unit", "bogus"))))
                .toString());
        mock2.responses.add(new JsonObject()
                .add("stop_reason", "end_turn")
                .add("content", new JsonArray()
                        .add(new JsonObject().add("type", "text").add("text", "There is no such unit.")))
                .toString());

        Agent agent2 = new Agent(new AnthropicClient(mock2, "test-model"), tools, "test system");
        agent2.ask("Tell me about Bogus");

        JsonObject errResult = Json.parse(mock2.requests.get(1)).asObject()
                .get("messages").asArray().get(2).asObject()
                .get("content").asArray().get(0).asObject();
        check(errResult.getBoolean("is_error", false), "unknown unit flagged with is_error");
        check(errResult.getString("content", "").contains("Available units"),
                "error message lists valid units so the model can self-correct");

        System.out.println("\nALL CHECKS PASSED");
    }

    private static void check(boolean ok, String what) {
        if (!ok) {
            throw new AssertionError("FAILED: " + what);
        }
        System.out.println("ok: " + what);
    }
}
