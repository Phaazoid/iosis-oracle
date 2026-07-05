package dev.manzella.iosis;

import java.nio.file.Path;
import java.util.Scanner;

/**
 * Iosis Oracle: a CLI assistant that answers questions about Iosis game data
 * by letting Claude call tools (function calling) against the local JSON files.
 *
 * Usage:
 *   export ANTHROPIC_API_KEY=sk-ant-...
 *   java -cp <classes> dev.manzella.iosis.Main [path/to/units.json]
 */
public class Main {

    private static final String SYSTEM_PROMPT = """
            You are the Iosis Oracle, an assistant for the tactical RPG Iosis. Answer questions \
            about the game's units by using the tools available to you. Ground every claim in \
            tool results rather than guessing; if the data doesn't answer the question, say so. \
            If a question is unrelated to Iosis, decline briefly.""";

    public static void main(String[] args) throws Exception {
        String apiKey = System.getenv("ANTHROPIC_API_KEY");
        if (apiKey == null || apiKey.isBlank()) {
            System.err.println("Set ANTHROPIC_API_KEY first, e.g.  export ANTHROPIC_API_KEY=sk-ant-...");
            System.exit(1);
        }

        String model = System.getenv().getOrDefault("IOSIS_ORACLE_MODEL", "claude-sonnet-4-6");
        Path dataFile = Path.of(args.length > 0 ? args[0] : "data/units.json");

        GameData data = new GameData(dataFile);
        Tools tools = new Tools(data);
        AnthropicClient client = new AnthropicClient(new AnthropicClient.HttpTransport(apiKey), model);
        Agent agent = new Agent(client, tools, SYSTEM_PROMPT);

        System.out.println("Iosis Oracle \u2014 ask about your game data (model: " + model
                + ", data: " + dataFile + "). Type 'exit' to quit.");

        Scanner in = new Scanner(System.in);
        while (true) {
            System.out.print("\n> ");
            if (!in.hasNextLine()) {
                break;
            }
            String line = in.nextLine().trim();
            if (line.isEmpty()) {
                continue;
            }
            if (line.equalsIgnoreCase("exit") || line.equalsIgnoreCase("quit")) {
                break;
            }
            try {
                System.out.println("\n" + agent.ask(line));
            } catch (Exception e) {
                System.err.println("Request failed: " + e.getMessage());
            }
        }
    }
}
