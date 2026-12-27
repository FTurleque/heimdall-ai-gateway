package io.heimdall.gateway;

import io.heimdall.gateway.domain.Answer;
import io.heimdall.gateway.domain.InferencePort;
import io.heimdall.gateway.domain.ModelLoad;
import io.heimdall.gateway.domain.ModelLoading;
import io.heimdall.gateway.domain.OutputSchema;
import java.time.Duration;

/** Summary engine that always answers, for tests that only need its admission. */
final class AnsweringEngine implements InferencePort {

    @Override
    public Answer summarize(String text, OutputSchema schema, Duration remaining, ModelLoading loading) {
        return new Answer.Text("résumé");
    }

    @Override
    public boolean reachable(Duration remaining) {
        return true;
    }

    @Override
    public boolean ready(Duration remaining) {
        return true;
    }

    @Override
    public ModelLoad modelLoad() {
        return TestLoads.IN_MEMORY;
    }
}
