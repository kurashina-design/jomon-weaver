package jp.kurashina.jomon;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

record ExplainedMethod(String signature, String metadataKey, String details, SingleResult.Decision singleResult) {
    private static final ObjectMapper OPTIONS = new ObjectMapper().enable(JsonParser.Feature.ALLOW_SINGLE_QUOTES);
    private static final Pattern LEGACY_TOKEN = Pattern.compile(
            "'(?:\\\\.|[^'\\\\])*'|\"(?:\\\\.|[^\"\\\\])*\"|\\b(?:True|False|None)\\b");

    ExplainedMethod(String signature, String metadataKey, String details) {
        this(signature, metadataKey, details, null);
    }

    static ExplainedMethod legacy(String signature, String key, String details) {
        return legacy(signature, key, details, null);
    }

    static ExplainedMethod legacy(String signature, String key, String details, SingleResult.Decision decision) {
        return new ExplainedMethod(signature, key, "{" + details + "}", decision);
    }

    static ExplainedMethod of(String signature, String key, JsonNode details) {
        return new ExplainedMethod(signature, key, details.isMissingNode() ? "{}" : details.toString());
    }

    String declaration() {
        return signature.endsWith(";") ? signature.substring(0, signature.length() - 1) : signature;
    }

    JsonNode options() throws IOException {
        String json = LEGACY_TOKEN.matcher(details).replaceAll(match -> Matcher.quoteReplacement(switch (match.group()) {
            case "True" -> "true";
            case "False" -> "false";
            case "None" -> "null";
            default -> match.group();
        }));
        return OPTIONS.readTree(json);
    }
}
