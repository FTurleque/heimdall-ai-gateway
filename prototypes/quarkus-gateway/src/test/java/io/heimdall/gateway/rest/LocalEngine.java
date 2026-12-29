package io.heimdall.gateway.rest;

import io.heimdall.gateway.TestLoads;
import io.heimdall.gateway.domain.Answer;
import io.heimdall.gateway.domain.InferencePort;
import io.heimdall.gateway.domain.ModelLoad;
import io.heimdall.gateway.domain.ModelLoading;
import io.heimdall.gateway.domain.OutputSchema;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

/** Summary engine in the memory of the test: it keeps the texts it receives. */
final class LocalEngine implements InferencePort {

    /** What precedes the answer. */
    @FunctionalInterface
    interface Work {
        void run(ModelLoading loading) throws InterruptedException;
    }

    final List<String> texts = new CopyOnWriteArrayList<>();
    private final boolean reachable;
    private final Work work;

    LocalEngine() {
        this(true, loading -> { });
    }

    LocalEngine(boolean reachable, Work work) {
        this.reachable = reachable;
        this.work = work;
    }

    @Override
    public Answer summarize(String text, OutputSchema schema, Duration remaining, ModelLoading loading) throws InterruptedException {
        texts.add(text);
        work.run(loading);
        return schema == null ? new Answer.Text("Résumé.") : new Answer.Structured(Map.of("type", schema.definition().get("type")));
    }

    @Override
    public boolean reachable(Duration remaining) {
        return reachable;
    }

    @Override
    public boolean ready(Duration remaining) {
        return reachable;
    }

    @Override
    public ModelLoad modelLoad() {
        return TestLoads.IN_MEMORY;
    }
}
