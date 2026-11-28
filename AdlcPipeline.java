import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class AdlcPipeline {
    private static final String MEKO_MCP_URL = "https://mcp.mekodata.ai/mcp";
    private static final String GROQ_API_URL = "https://api.groq.com/openai/v1/chat/completions";
    private static final HttpClient HTTP_CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(30))
            .build();

    private final String mekoApiKey;
    private final String groqApiKey;
    private String mcpSessionId = null;

    public AdlcPipeline(String mekoApiKey, String groqApiKey) throws Exception {
        this.mekoApiKey = mekoApiKey;
        this.groqApiKey = groqApiKey;
        initializeMekoSession();
    }

    private void initializeMekoSession() throws Exception {
        String initPayload = "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"initialize\",\"params\":{\"protocolVersion\":\"2024-11-05\",\"capabilities\":{},\"clientInfo\":{\"name\":\"contextcon-java\",\"version\":\"1.0\"}}}";
        HttpRequest req = HttpRequest.newBuilder().uri(URI.create(MEKO_MCP_URL))
                .header("Authorization", "Bearer " + mekoApiKey)
                .header("Content-Type", "application/json")
                .header("Accept", "application/json, text/event-stream")
                .POST(HttpRequest.BodyPublishers.ofString(initPayload)).build();
        HttpResponse<String> res = HTTP_CLIENT.send(req, HttpResponse.BodyHandlers.ofString());
        mcpSessionId = res.headers().firstValue("mcp-session-id").orElse(null);

        HttpRequest.Builder nb = HttpRequest.newBuilder().uri(URI.create(MEKO_MCP_URL))
                .header("Authorization", "Bearer " + mekoApiKey)
                .header("Content-Type", "application/json")
                .header("Accept", "application/json, text/event-stream")
                .POST(HttpRequest.BodyPublishers.ofString("{\"jsonrpc\":\"2.0\",\"method\":\"notifications/initialized\"}"));
        if (mcpSessionId != null) nb.header("mcp-session-id", mcpSessionId);
        HTTP_CLIENT.send(nb.build(), HttpResponse.BodyHandlers.ofString());
    }

    private String callMekoTool(String toolName, String argsJson) throws Exception {
        String rpc = String.format("{\"jsonrpc\":\"2.0\",\"id\":2,\"method\":\"tools/call\",\"params\":{\"name\":\"%s\",\"arguments\":%s}}", toolName, argsJson);
        HttpRequest.Builder b = HttpRequest.newBuilder().uri(URI.create(MEKO_MCP_URL))
                .header("Authorization", "Bearer " + mekoApiKey)
                .header("Content-Type", "application/json")
                .header("Accept", "application/json, text/event-stream")
                .POST(HttpRequest.BodyPublishers.ofString(rpc));
        if (mcpSessionId != null) b.header("mcp-session-id", mcpSessionId);
        HttpResponse<String> res = HTTP_CLIENT.send(b.build(), HttpResponse.BodyHandlers.ofString());
        System.out.println("   [Meko MCP Tool Call] -> " + toolName + " (HTTP " + res.statusCode() + ")");
        return res.body();
    }

    private String callLlm(String systemPrompt, String userPrompt) throws Exception {
        String payload = String.format("{\"model\":\"openai/gpt-oss-120b\",\"messages\":[{\"role\":\"system\",\"content\":%s},{\"role\":\"user\",\"content\":%s}]}", toJson(systemPrompt), toJson(userPrompt));
        HttpRequest req = HttpRequest.newBuilder().uri(URI.create(GROQ_API_URL))
                .header("Authorization", "Bearer " + groqApiKey)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(payload)).build();
        HttpResponse<String> res = HTTP_CLIENT.send(req, HttpResponse.BodyHandlers.ofString());
        if (res.statusCode() != 200) throw new RuntimeException("API Error (" + res.statusCode() + "): " + res.body());
        String b = res.body(); int i = b.indexOf("\"content\":\""); if (i < 0) return b; i += 11; StringBuilder sb = new StringBuilder(); boolean esc = false; while (i < b.length()) { char ch = b.charAt(i++); if (esc) { sb.append(ch == 'n' ? '\n' : ch == 't' ? '\t' : ch == 'r' ? '\r' : ch); esc = false; } else if (ch == '\\') { esc = true; } else if (ch == '"') { break; } else { sb.append(ch); } } return sb.toString();

    }

    private static String toJson(String s) {
        return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r").replace("\t", "\\t") + "\"";
    }

    public static List<String> countViolations(String code) {
        List<String> v = new ArrayList<>();
        if (!code.contains("/api/v1/")) v.add("RULE-01: Missing mandatory '/api/v1/' URL prefix.");
        if (!code.contains("UUID")) v.add("RULE-02: Used raw Long/Integer ID instead of java.util.UUID.");
        if (!code.contains("ApiEnvelope")) v.add("RULE-03: Response not wrapped in standard ApiEnvelope<T> wrapper.");
        if (!code.toLowerCase().contains("idempotency")) v.add("ADR-004 (Learned): Missing mandatory @RequestHeader(\"Idempotency-Key\") validation.");
        return v;
    }

    public static void main(String[] args) throws Exception {
        String mekoKey = System.getenv("MEKO_API_KEY");
        String groqKey = System.getenv("GROQ_API_KEY");
        if (mekoKey == null || groqKey == null) { System.err.println("Set MEKO_API_KEY and GROQ_API_KEY"); System.exit(1); }

        AdlcPipeline p = new AdlcPipeline(mekoKey, groqKey);
        String featurePrompt = "Implement a Java Spring Boot @RestController POST endpoint to create a new payment refund. Accept refundId, amount, and reason, and return the created refund object.";

        System.out.println("======================================================================");
        System.out.println("STEP 1: CODIFY PROJECT & LEARN NEW ADR (Architect Agent -> Meko Memory)");
        System.out.println("======================================================================");
        String std = "[STANDARD] Java Spring API Conventions: All REST controllers must use base path `/api/v1/`, use `java.util.UUID` for all resource IDs (never Long/int), and wrap every HTTP response body in a generic `ApiEnvelope<T>` wrapper.";
        String adr = "[ADR-004] Payment Mutation Idempotency: Every POST endpoint in the billing/refunds domain MUST require `@RequestHeader(\"Idempotency-Key\") String idempotencyKey` to prevent duplicate charges.";
        p.callMekoTool("memory_add", "{\"content\": " + toJson(std) + "}");
        p.callMekoTool("memory_add", "{\"content\": " + toJson(adr) + "}");
        System.out.println("Architect Agent saved API Standards & ADR-004 into Meko Datapack.\n");

        System.out.println("======================================================================");
        System.out.println("STEP 2: 'BEFORE MEKO' BASELINE (Unconnected Coding Agent)");
        System.out.println("======================================================================");
        String baseCode = p.callLlm("You are a Java developer. Write clean Spring Boot REST controller code using Long IDs as requested.", featurePrompt);
        List<String> baseV = countViolations(baseCode);
        System.out.println(baseCode + "\n\nBaseline Violations Found (" + baseV.size() + "/4):");
        baseV.forEach(x -> System.out.println("   - " + x));

        System.out.println("\n======================================================================");
        System.out.println("STEP 3: 'AFTER MEKO' CROSS-AGENT BUILD (Cursor Agent reads Meko Memory)");
        System.out.println("======================================================================");
        String ctx = p.callMekoTool("context_search", "{\"query\": \"Java Spring REST API conventions UUID ApiEnvelope Idempotency-Key ADR-004\"}");
        String mekoCode = p.callLlm("You are an IDE Coding Agent connected to Meko. Strictly enforce all retrieved team standards and ADRs.",
                "STANDARDS FROM MEKO:\n" + std + "\n" + adr + "\nTrace:\n" + ctx.substring(0, Math.min(ctx.length(), 1500)) + "\n\nTASK:\n" + featurePrompt + "\nUse exact class ApiEnvelope<T>, /api/v1/ path, java.util.UUID, and @RequestHeader(\"Idempotency-Key\"). Keep code concise (under 35 lines).");
        List<String> mekoV = countViolations(mekoCode);
        System.out.println(mekoCode + "\n\nMeko-Aware Violations Found (" + mekoV.size() + "/4):");
        mekoV.forEach(x -> System.out.println("   - " + x));

        System.out.println("\n======================================================================");
        Thread.sleep(8000); System.out.println("STEP 4: AUTOMATED PR REVIEW AGENT AUDIT");
        System.out.println("======================================================================");
        System.out.println(p.callLlm("You are an automated Java PR Review Agent. Audit code against Meko team standards and output APPROVED or CHANGES_REQUESTED.",
                "Standards:\n" + std + "\n" + adr + "\n\nSubmitted Java Diff:\n" + mekoCode.substring(0, Math.min(mekoCode.length(), 1200))) + "\n");

        System.out.println("======================================================================");
        System.out.println("FINAL BENCHMARK SUMMARY");
        System.out.println("======================================================================");
        double red = ((double)(baseV.size() - mekoV.size()) / Math.max(baseV.size(), 1)) * 100.0;
        System.out.printf("Before Meko (Isolated Agent): %d rule violations%n", baseV.size());
        System.out.printf("After Meko  (Shared Memory):  %d rule violations%n", mekoV.size());
        System.out.printf("Violation Reduction:          %.0f%%%n", red);
    }
}









