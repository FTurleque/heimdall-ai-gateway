package io.heimdall.gateway;

import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.restassured.path.json.JsonPath;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Counters read through the HTTP contract. They last as long as the server: a test compares two readings. */
record PublishedMetrics(Map<String, Integer> requests, Map<String, Integer> admitted, Map<String, Integer> engineMs) {

    static final String TOKEN = "test-token-vigie-test-token-vigie";
    private static final Pattern LINE = Pattern.compile("^(\\w+) client=(\\S+) .*?\\boutcome=(\\w+)");

    static PublishedMetrics read() {
        JsonPath body = given().auth().oauth2(TOKEN).get("/v1/metrics").then().statusCode(200).extract().jsonPath();
        Map<String, Integer> requests = new TreeMap<>();
        for (Map<String, Object> measure : body.<Map<String, Object>>getList("requests")) {
            requests.put(measure.get("client") + " " + measure.get("operation") + " " + measure.get("outcome"), (Integer) measure.get("count"));
        }
        Map<String, Integer> admitted = new TreeMap<>();
        Map<String, Integer> engineMs = new TreeMap<>();
        for (Map<String, Object> load : body.<Map<String, Object>>getList("admitted")) {
            String key = load.get("client") + " " + load.get("operation");
            admitted.put(key, (Integer) load.get("count"));
            engineMs.put(key, (Integer) load.get("engineMs"));
        }
        return new PublishedMetrics(requests, admitted, engineMs);
    }

    /** What this reading adds to an earlier one, the readings themselves left out. */
    Map<String, Integer> requestsSince(PublishedMetrics earlier) {
        Map<String, Integer> added = new TreeMap<>();
        requests.forEach((key, count) -> {
            int more = count - earlier.requests.getOrDefault(key, 0);
            if (more != 0 && !key.contains(" metrics ")) {
                added.put(key, more);
            }
        });
        return added;
    }

    int admittedSince(PublishedMetrics earlier, String key) {
        return admitted.getOrDefault(key, 0) - earlier.admitted.getOrDefault(key, 0);
    }

    /** Each line of the log counts once under its application, its operation and its outcome, and nothing else counts. */
    static void assertAgree(PublishedMetrics earlier, List<String> lines) {
        Map<String, Integer> written = new TreeMap<>();
        for (String line : lines) {
            Matcher matcher = LINE.matcher(line);
            assertTrue(matcher.find(), line);
            written.merge(matcher.group(2) + " " + matcher.group(1) + " " + matcher.group(3), 1, Integer::sum);
        }
        assertEquals(written, read().requestsSince(earlier));
    }
}
