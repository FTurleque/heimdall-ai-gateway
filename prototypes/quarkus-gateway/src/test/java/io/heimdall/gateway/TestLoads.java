package io.heimdall.gateway;

import io.heimdall.gateway.domain.ModelLoad;
import io.heimdall.gateway.domain.ModelLoading;
import java.time.Duration;

/** Loads for tests about something else. */
public final class TestLoads {

    /** Work of a load. */
    @FunctionalInterface
    public interface Work {
        void run() throws InterruptedException;
    }

    /** Model the engine has in memory. */
    public static final ModelLoad IN_MEMORY = new ModelLoad() {

        @Override
        public boolean done(Duration remaining) {
            return true;
        }

        @Override
        public void run(Duration limit) {
            // Nothing to load.
        }
    };

    /** Lets every inference go on without a look at the memory of the engine. */
    public static final ModelLoading NONE = load -> { };

    private TestLoads() {
    }

    /** Model that is never in memory. */
    public static ModelLoad running(Work work) {
        return new ModelLoad() {

            @Override
            public boolean done(Duration remaining) {
                return false;
            }

            @Override
            public void run(Duration limit) throws InterruptedException {
                work.run();
            }
        };
    }
}
