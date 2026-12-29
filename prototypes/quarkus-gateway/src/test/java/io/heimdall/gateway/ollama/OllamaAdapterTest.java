package io.heimdall.gateway.ollama;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.heimdall.gateway.TestLoads;
import io.heimdall.gateway.TestProfiles;
import io.heimdall.gateway.TestRoutes;
import io.heimdall.gateway.domain.Answer;
import io.heimdall.gateway.domain.ChatMessage;
import io.heimdall.gateway.domain.GatewayFailure;
import io.heimdall.gateway.domain.GatewayFailure.Code;
import io.heimdall.gateway.domain.GenerationRequest;
import io.heimdall.gateway.domain.GenerationRoute;
import io.heimdall.gateway.domain.InstructionCounts;
import io.heimdall.gateway.domain.ModelLoad;
import io.heimdall.gateway.domain.ModelProfile;
import io.heimdall.gateway.domain.OutputSchema;
import io.heimdall.gateway.domain.PromptStrategy;
import io.heimdall.gateway.domain.RuntimeRule;
import io.heimdall.gateway.domain.StreamEnd;
import io.heimdall.gateway.domain.SummaryPrompt;
import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** What the adapter sends for a summary or a generation, and every answer of the engine it refuses. Texts are synthetic. */
@Timeout(20)
class OllamaAdapterTest {

    private static final Duration ENOUGH = Duration.ofSeconds(5);
    private static final String CHAT = "/api/chat";
    private static final String LOAD = "/api/generate";
    private static final String INSTRUCTION = "Consigne.";
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final OutputSchema SCHEMA = OutputSchema.of(Map.of("type", "object", "properties",
            Map.of("resume", Map.of("type", "string")), "required", List.of("resume")));
    private static final GenerationRoute ROUTE = TestRoutes.base("local:7b", 4_096, 128);
    private static final GenerationRequest REQUEST = new GenerationRequest("fiche", INSTRUCTION, "Texte.", null);

    private final List<String> fragments = new ArrayList<>();
    private ScriptedEngine engine;
    private OllamaAdapter adapter;

    @BeforeEach
    void start() throws IOException, InterruptedException {
        engine = new ScriptedEngine("local:7b");
        engine.answer(CHAT, output("Sortie."));
        adapter = adapter(ModelProfile.base("local:7b", 8_192, 400), Optional.of(INSTRUCTION));
        adapter.modelLoad().run(ENOUGH);
        engine.forget();
    }

    @AfterEach
    void stop() {
        Thread.interrupted();
        engine.close();
    }

    @Test
    void sendsASummaryWithItsInstructionItsBoundsAndItsSchema() throws Exception {
        engine.answer(CHAT, output("{\"resume\":\"Un.\"}"));
        assertEquals(new Answer.Structured(Map.of("resume", "Un.")), adapter.summarize("Texte.", SCHEMA, ENOUGH, TestLoads.NONE));
        assertSent(CHAT, "{'model':'local:7b','stream':false,'keep_alive':300,'messages':[{'role':'system','content':'Consigne.'},"
                + "{'role':'user','content':'<article>Texte.</article>'}],"
                + "'options':{'temperature':0,'seed':42,'num_ctx':8192,'num_predict':400},"
                + "'format':{'type':'object','properties':{'resume':{'type':'string'}},'required':['resume']}}");
        assertEquals(List.of("/api/status", CHAT), engine.paths());
    }

    @Test
    void leavesTheInstructionAndTheOptionsToAnEmbeddedProfile() throws Exception {
        engine.answer("/api/show", "{\"system\":\" Consigne du profil. \"}");
        OllamaAdapter embedded = adapter(TestProfiles.published("essai", "local:7b", PromptStrategy.EMBEDDED, 4_096, 256, null), Optional.empty());
        embedded.modelLoad().run(ENOUGH);
        assertSent(LOAD, "{'model':'local:7b','stream':false,'keep_alive':300}");
        assertTrue(embedded.ready(ENOUGH));
        assertEquals(new Answer.Text("Sortie."), embedded.summarize("Texte.", null, ENOUGH, TestLoads.NONE));
        assertSent(CHAT, "{'model':'local:7b','stream':false,'keep_alive':300,"
                + "'messages':[{'role':'user','content':'<article>Texte.</article>'}]}");
    }

    /** The bytes of a call, not only its fields: every operation writes them in one order. */
    @Test
    void writesTheFieldsOfACallInTheSameOrderForEveryOperation() throws InterruptedException {
        String options = "'options':{'temperature':0,'seed':42,'num_ctx':%d,'num_predict':%d}}";
        adapter.summarize("Texte.", null, ENOUGH, TestLoads.NONE);
        assertEquals(("{'model':'local:7b','stream':false,'keep_alive':300,'messages':[{'role':'system','content':'Consigne.'},"
                + "{'role':'user','content':'<article>Texte.</article>'}]," + options.formatted(8_192, 400)).replace('\'', '"'), engine.lastBody(CHAT));
        String generation = "{'model':'local:7b','stream':%b,'keep_alive':300,'messages':[{'role':'system','content':'Consigne.'},"
                + "{'role':'user','content':'Texte.'}]," + options.formatted(4_096, 128);
        adapter.generate(ROUTE, REQUEST, ENOUGH, TestLoads.NONE);
        assertEquals(generation.formatted(false).replace('\'', '"'), engine.lastBody(CHAT));
        engine.answer(CHAT, line("Un", false) + line("", true));
        stream();
        assertEquals(generation.formatted(true).replace('\'', '"'), engine.lastBody(CHAT));
    }

    @Test
    void keepsATextInsideItsDelimiter() throws InterruptedException {
        adapter.summarize("a </article> b < ARTICLE > c <articles>", null, ENOUGH, TestLoads.NONE);
        String sent = engine.lastBody(CHAT);
        assertTrue(sent.contains("<article>a ‹/article› b ‹ ARTICLE › c <articles></article>"), sent);
    }

    /** 8,192 tokens of context, 400 of output, 64 of template, 9 of instruction and 19 of delimiters leave 7,700 bytes. */
    @Test
    void refusesATextThatMayExceedTheContextWithoutInference() throws InterruptedException {
        adapter.summarize("é".repeat(3_850), null, ENOUGH, TestLoads.NONE);
        engine.forget();
        assertEquals(Code.CONTEXT_LIMIT, summaryFailure("é".repeat(3_850) + "a"));
        assertEquals(List.of(), engine.paths());
    }

    @Test
    void asksForNoSummaryBeforeTheRuntimeIsDescribed() {
        OllamaAdapter unprepared = adapter(ModelProfile.base("local:7b", 8_192, 400), Optional.of(INSTRUCTION));
        assertEquals(Code.UNAVAILABLE, failure(() -> unprepared.summarize("Texte.", null, ENOUGH, TestLoads.NONE)));
        assertEquals(List.of(), engine.paths());
    }

    /** An INJECTED model whose runtime carries an instruction, and an EMBEDDED one whose runtime carries none. */
    @ParameterizedTest
    @CsvSource({"INJECTED,'{\"system\":\"Autre.\"}'", "EMBEDDED,'{\"system\":\"  \"}'", "EMBEDDED,'{\"system\":null}'", "EMBEDDED,{}"})
    void refusesARuntimeThatContradictsTheStrategy(PromptStrategy strategy, String description) throws InterruptedException {
        engine.answer("/api/show", description);
        OllamaAdapter contradicted = adapter(new ModelProfile("essai", "0.1.0", "local:7b", new RuntimeRule(strategy, 8_192, 400), Optional.empty()),
                strategy == PromptStrategy.INJECTED ? Optional.of(INSTRUCTION) : Optional.empty());
        contradicted.modelLoad().run(ENOUGH);
        assertFalse(contradicted.ready(ENOUGH));
        assertEquals(Code.UNAVAILABLE, failure(() -> contradicted.summarize("Texte.", null, ENOUGH, TestLoads.NONE)));
        GenerationRoute route = new GenerationRoute("local:7b", new RuntimeRule(strategy, 4_096, 128), ENOUGH, 4_000, Optional.empty());
        GenerationRequest request = new GenerationRequest("fiche", strategy == PromptStrategy.INJECTED ? INSTRUCTION : null, "Texte.", null);
        assertEquals(Code.UNAVAILABLE, failure(() -> contradicted.generate(route, request, ENOUGH, TestLoads.NONE)));
        assertFalse(engine.paths().contains(CHAT));
    }

    @ParameterizedTest
    @ValueSource(strings = {"[]", "{\"system\":1}", "?"})
    void refusesAnUnreadableDescriptionOfTheRuntime(String description) {
        engine.answer("/api/show", description);
        assertFalse(adapter.ready(ENOUGH));
        assertEquals(Code.BAD_RESPONSE, failure(() -> adapter.modelLoad().run(ENOUGH)));
        assertEquals(Code.BAD_RESPONSE, generationFailure());
        assertFalse(engine.paths().contains(CHAT));
        assertFalse(engine.paths().contains(LOAD));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"cloud\":{\"disabled\":false}}", "{\"cloud\":{}}", "?", ""})
    void sendsNothingToAnEngineWhoseCloudIsNotDisabled(String status) {
        engine.answer("/api/status", status);
        assertFalse(adapter.reachable(ENOUGH));
        assertEquals(Code.UNAVAILABLE, summaryFailure("Texte."));
        assertEquals(Code.UNAVAILABLE, generationFailure());
        assertEquals(Code.UNAVAILABLE, streamFailure());
        assertEquals(Code.UNAVAILABLE, failure(() -> adapter.modelLoad().run(ENOUGH)));
        assertEquals(Set.of("/api/status"), Set.copyOf(engine.paths()));
    }

    /** A state that never comes is a delay reached, not an unreadable state. */
    @Test
    void LOC_03_keepsTheTimeoutOfAStateThatNeverComes() {
        engine.silence("/api/status");
        assertEquals(Code.TIMEOUT, failure(() -> adapter.summarize("Texte.", null, Duration.ofMillis(300), TestLoads.NONE)));
        assertEquals(List.of("/api/status"), engine.paths());
    }

    /** The engine holds another digest under the name of the profile, or no longer holds this name. */
    @ParameterizedTest
    @ValueSource(strings = {"{\"models\":[{\"name\":\"local:7b\",\"digest\":\"1111111111111111111111111111111111111111111111111111111111111111\"}]}",
        "{\"models\":[]}"})
    void sendsNothingToARuntimeThatIsNotTheQualifiedOne(String held) throws InterruptedException {
        ModelProfile profile = TestProfiles.published("essai", "local:7b", PromptStrategy.EMBEDDED, 4_096, 256, null);
        engine.answer("/api/show", "{\"system\":\"Consigne du profil.\"}");
        OllamaAdapter qualified = adapter(profile, Optional.empty());
        qualified.modelLoad().run(ENOUGH);
        engine.answer("/api/tags", held);
        engine.forget();
        assertFalse(qualified.ready(ENOUGH));
        assertEquals(Code.UNAVAILABLE, failure(() -> qualified.modelLoad().run(ENOUGH)));
        assertEquals(Code.UNAVAILABLE, failure(() -> qualified.summarize("Texte.", null, ENOUGH, TestLoads.NONE)));
        GenerationRoute route = GenerationRoute.of(profile, ENOUGH, 4_000);
        GenerationRequest request = new GenerationRequest("fiche", null, "Texte.", null);
        assertEquals(Code.UNAVAILABLE, failure(() -> qualified.generate(route, request, ENOUGH, TestLoads.NONE)));
        assertFalse(engine.paths().contains(CHAT));
        assertFalse(engine.paths().contains(LOAD));
    }

    @Test
    void refusesAnOutputThatIsNotWholeOrNotReadable() {
        for (String answer : List.of("?", "[]", "{}", chat("Sortie.", false, "stop"), chat("Sortie.", true, "length"), output(""), output(" \u00A0\n"),
                "{\"message\":{\"content\":\"Sortie.\"},\"done\":true}", output("a".repeat(4_001)))) {
            engine.answer(CHAT, answer);
            assertEquals(Code.BAD_RESPONSE, summaryFailure("Texte."), answer);
            assertEquals(Code.BAD_RESPONSE, generationFailure(), answer);
        }
    }

    @Test
    void countsAnOutputInCodePointsWithoutItsEdgeBlanks() throws InterruptedException {
        String longest = Character.toString(0x1F600).repeat(4_000);
        engine.answer(CHAT, output(" \n" + longest + "\n "));
        assertEquals(new Answer.Text(longest), adapter.summarize("Texte.", null, ENOUGH, TestLoads.NONE));
        assertEquals(new Answer.Text(longest), adapter.generate(ROUTE, REQUEST, ENOUGH, TestLoads.NONE));
    }

    @ParameterizedTest
    @ValueSource(strings = {"Texte.", "[]", "\"resume\"", "{}", "{\"resume\":1}", "{\"resume\":\"Un.\"} suite"})
    void refusesAnOutputOutsideTheSchema(String output) {
        engine.answer(CHAT, output(output));
        assertEquals(Code.BAD_RESPONSE, failure(() -> adapter.summarize("Texte.", SCHEMA, ENOUGH, TestLoads.NONE)));
    }

    @Test
    void takesAnEngineErrorForAnUnavailableEngineAndAnOversizedAnswerForABadOne() {
        engine.answer(CHAT, 500, "{}");
        assertEquals(Code.UNAVAILABLE, summaryFailure("Texte."));
        assertEquals(Code.UNAVAILABLE, generationFailure());
        assertEquals(Code.UNAVAILABLE, streamFailure());
        engine.answer(CHAT, "{\"padding\":\"" + "a".repeat(1 << 20) + "\"," + output("Sortie.").substring(1));
        assertEquals(Code.BAD_RESPONSE, summaryFailure("Texte."));
        assertEquals(Code.BAD_RESPONSE, generationFailure());
    }

    @Test
    void sendsAGenerationWithTheBoundsOfItsRouteAndItsSchema() throws Exception {
        engine.answer(CHAT, output("{\"resume\":\"Un.\"}"));
        List<ChatMessage> turns = List.of(new ChatMessage("user", "Un"), new ChatMessage("assistant", "Deux"), new ChatMessage("user", "Trois"));
        GenerationRequest conversation = new GenerationRequest("fiche", INSTRUCTION, null, turns, SCHEMA);
        List<ModelLoad> awaited = new ArrayList<>();
        assertEquals(new Answer.Structured(Map.of("resume", "Un.")), adapter.generate(ROUTE, conversation, ENOUGH, awaited::add));
        assertSent(CHAT, "{'model':'local:7b','stream':false,'keep_alive':300,'messages':[{'role':'system','content':'Consigne.'},"
                + "{'role':'user','content':'Un'},{'role':'assistant','content':'Deux'},{'role':'user','content':'Trois'}],"
                + "'options':{'temperature':0,'seed':42,'num_ctx':4096,'num_predict':128},"
                + "'format':{'type':'object','properties':{'resume':{'type':'string'}},'required':['resume']}}");
        awaited.getFirst().run(ENOUGH);
        assertSent(LOAD, "{'model':'local:7b','stream':false,'keep_alive':300,'options':{'num_ctx':4096}}");
    }

    @Test
    void waitsForTheModelOfEachOperationBeforeItsInference() throws InterruptedException {
        List<List<String>> before = new ArrayList<>();
        adapter.summarize("Texte.", null, ENOUGH, load -> before.add(engine.paths()));
        engine.forget();
        adapter.generate(ROUTE, REQUEST, ENOUGH, load -> before.add(engine.paths()));
        engine.forget();
        engine.answer(CHAT, line("Un", false) + line("", true));
        adapter.stream(ROUTE, REQUEST, ENOUGH, load -> before.add(engine.paths()), fragments::add);
        assertEquals(List.of(List.of("/api/status"), List.of("/api/status", "/api/show"), List.of("/api/status", "/api/show")), before);
    }

    /** 4,096 tokens of context, 128 of output, 64 of template and 6 bytes of text leave 3,898 tokens to the instruction. */
    @ParameterizedTest
    @CsvSource({"3898,", "3899,CONTEXT_LIMIT", ",UNAVAILABLE"})
    void judgesTheInstructionOfTheRuntimeByItsCountAndAsksForAMissingOne(Integer count, Code expected) {
        engine.answer("/api/show", "{\"system\":\"" + "i".repeat(4_000) + "\"}");
        ModelProfile profile = TestProfiles.published("essai", "local:7b", PromptStrategy.EMBEDDED, 4_096, 128, null);
        List<ModelProfile> asked = new ArrayList<>();
        OllamaAdapter counting = adapter(profile, Optional.empty(), new InstructionCounts() {
            @Override
            public OptionalInt tokens(ModelProfile counted) {
                return count == null ? OptionalInt.empty() : OptionalInt.of(count);
            }

            @Override
            public void request(ModelProfile missing) {
                asked.add(missing);
            }
        });
        GenerationRequest request = new GenerationRequest("fiche", null, "Texte.", null);
        Executable call = () -> counting.generate(GenerationRoute.of(profile, ENOUGH, 4_000), request, ENOUGH, TestLoads.NONE);
        if (expected == null) {
            assertDoesNotThrow(call);
        } else {
            assertEquals(expected, failure(call));
            assertFalse(engine.paths().contains(CHAT));
        }
        assertEquals(count == null ? List.of(profile) : List.of(), asked);
    }

    @Test
    void relaysTheFragmentsOfAStreamUntilItsEnd() throws Exception {
        engine.answer(CHAT, line("Un ", false) + "\n" + line("", false) + line("deux", false) + line("", true) + line("après", false));
        assertEquals(StreamEnd.COMPLETE, stream());
        assertEquals(List.of("Un ", "deux"), fragments);
        assertSent(CHAT, "{'model':'local:7b','stream':true,'keep_alive':300,'messages':[{'role':'system','content':'Consigne.'},"
                + "{'role':'user','content':'Texte.'}],'options':{'temperature':0,'seed':42,'num_ctx':4096,'num_predict':128}}");
    }

    @Test
    void tellsAStreamCutAtItsBoundEvenBlank() throws InterruptedException {
        engine.answer(CHAT, line("Un", false) + chat("", true, "length") + "\n");
        assertEquals(StreamEnd.TRUNCATED, stream());
        engine.answer(CHAT, chat("", true, "length") + "\n");
        assertEquals(StreamEnd.TRUNCATED, stream());
    }

    @Test
    void refusesAStreamThatIsBlankUnreadableOrEndsForAnotherReason() {
        for (String answer : List.of(line(" ", false) + line("", true), line("", true), line("Un", false) + chat("", true, "autre"),
                line("Un", false) + "?\n", line("Un", false) + "[]\n", line("a".repeat(4_000), false) + line("b", false) + line("", true))) {
            engine.answer(CHAT, answer);
            assertEquals(Code.BAD_RESPONSE, streamFailure(), answer);
        }
    }

    @Test
    void takesAStreamWithAnErrorOrWithoutItsEndForAnUnavailableEngine() {
        for (String answer : List.of(line("Un", false) + "{\"error\":\"panne\"}\n", line("Un", false), "")) {
            engine.answer(CHAT, answer);
            assertEquals(Code.UNAVAILABLE, streamFailure(), answer);
        }
    }

    @Test
    void acceptsAStreamOfExactlyTheLongestOutput() throws InterruptedException {
        engine.answer(CHAT, line(" " + "a".repeat(3_999), false) + line("b ", false) + line("", true));
        assertEquals(StreamEnd.COMPLETE, stream());
        assertEquals(2, fragments.size());
    }

    @Test
    void loadsTheModelWithTheContextOfItsRequests() throws Exception {
        ModelLoad load = adapter.modelLoad();
        load.run(ENOUGH);
        assertEquals(List.of("/api/status", "/api/show", LOAD), engine.paths());
        assertSent(LOAD, "{'model':'local:7b','stream':false,'keep_alive':300,'options':{'num_ctx':8192}}");
        assertTrue(load.done(ENOUGH));
        engine.answer("/api/ps", "{\"models\":[{\"name\":\"local:7b\",\"context_length\":4096}]}");
        assertFalse(load.done(ENOUGH), "a model in memory with another context is loaded again");
        engine.answer("/api/ps", "{\"models\":[{\"name\":\"local:7b\",\"context_length\":8192}]}");
        assertTrue(load.done(ENOUGH));
        engine.answer(LOAD, 500, "{}");
        assertEquals(Code.UNAVAILABLE, failure(() -> load.run(ENOUGH)));
    }

    @Test
    void isNeitherReachableNorReadyForAnInterruptedProbeAndKeepsTheInterruption() {
        assertTrue(adapter.reachable(ENOUGH));
        Thread.currentThread().interrupt();
        assertFalse(adapter.reachable(ENOUGH));
        assertTrue(Thread.interrupted());
        Thread.currentThread().interrupt();
        assertFalse(adapter.ready(ENOUGH));
        assertTrue(Thread.interrupted());
    }

    @Test
    void refusesARouteTowardsACloudModel() {
        assertDoesNotThrow(() -> adapter.requireLocal(ROUTE));
        assertThrows(IllegalStateException.class, () -> adapter.requireLocal(TestRoutes.base("distant:cloud", 4_096, 128)));
    }

    @Test
    void refusesASecondOwnerOfTheInstructionOrNone() {
        assertThrows(IllegalStateException.class, () -> adapter(ModelProfile.base("local:7b", 8_192, 400), Optional.empty()));
        ModelProfile embedded = TestProfiles.published("essai", "local:7b", PromptStrategy.EMBEDDED, 4_096, 256, null);
        assertThrows(IllegalStateException.class, () -> adapter(embedded, Optional.of(INSTRUCTION)));
    }

    private OllamaAdapter adapter(ModelProfile profile, Optional<String> instruction) {
        return adapter(profile, instruction, TestProfiles.NO_COUNTS);
    }

    private OllamaAdapter adapter(ModelProfile profile, Optional<String> instruction, InstructionCounts counts) {
        return new OllamaAdapter(new OllamaAdapter.Settings(engine.address(), Set.of(), profile, instruction, new SummaryPrompt("<article>{text}</article>"), 42,
                Duration.ofMinutes(5)), JSON, counts);
    }

    private StreamEnd stream() throws InterruptedException {
        return adapter.stream(ROUTE, REQUEST, ENOUGH, TestLoads.NONE, fragments::add);
    }

    private Code summaryFailure(String text) {
        return failure(() -> adapter.summarize(text, null, ENOUGH, TestLoads.NONE));
    }

    private Code generationFailure() {
        return failure(() -> adapter.generate(ROUTE, REQUEST, ENOUGH, TestLoads.NONE));
    }

    private Code streamFailure() {
        return failure(this::stream);
    }

    private static Code failure(Executable call) {
        return assertThrows(GatewayFailure.class, call).code();
    }

    /** @param expected JSON written with apostrophes */
    private void assertSent(String path, String expected) throws JsonProcessingException {
        assertEquals(JSON.readTree(expected.replace('\'', '"')), JSON.readTree(engine.lastBody(path)));
    }

    private static String output(String content) {
        return chat(content, true, "stop");
    }

    /** Line of a stream: a fragment, or a normal stop. */
    private static String line(String content, boolean last) {
        return (last ? output(content) : "{\"message\":{\"content\":" + JSON.valueToTree(content) + "},\"done\":false}") + "\n";
    }

    private static String chat(String content, boolean done, String reason) {
        return "{\"message\":{\"content\":" + JSON.valueToTree(content) + "},\"done\":" + done + ",\"done_reason\":\"" + reason + "\"}";
    }
}
