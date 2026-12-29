package io.heimdall.gateway.rest;

import io.heimdall.gateway.domain.Operations;
import io.heimdall.gateway.domain.OutputCheck;
import io.smallrye.config.ConfigMapping;
import io.smallrye.config.ConfigValue;
import io.smallrye.config.WithName;
import java.net.URI;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;

/** Server-side policy. Nothing here can be changed by a request. */
@ConfigMapping(prefix = "heimdall")
public interface GatewayConfig {

    Engine engine();

    Admission admission();

    Generation generation();

    Profiles profiles();

    /** Vector model and engine versions. Without it, every vector request is refused. */
    Optional<Vectors> vectors();

    /** Clients by alias. Without any client, every request is refused. */
    Map<String, Application> clients();

    /** Approved engine and model. */
    interface Engine {
        URI url();

        /** Hosts accepted besides loopback, for an isolated container network. */
        Optional<Set<String>> allowedHosts();

        /** Base model, called when no profile manifest is set. */
        String model();

        /**
         * Manifest of a profile published by JARVIS Watchtower. When set, its model, prompt strategy and bounds replace
         * {@link #model()}, {@link #contextTokens()} and {@link #outputTokens()}.
         */
        Optional<String> profileManifest();

        /** Instruction of the summary: required for a base model or an INJECTED profile, refused for an EMBEDDED one. */
        Optional<String> instruction();

        /** User message of the summary: {@code {text}} once, between {@code <article>} and {@code </article>} (INJ-05). */
        String messageTemplate();

        int contextTokens();

        int outputTokens();

        int seed();

        Duration keepAlive();

        Duration loadTimeout();

        /** Time between two loads or extensions of the approved model. */
        Duration refreshPeriod();
    }

    /** Approved vector model and the engine versions whose vectors are equivalent (VEC-03, VEC-05). */
    interface Vectors {

        /** Name of the model in the engine, absent when {@link #profileManifest()} is set. */
        Optional<String> model();

        /**
         * Manifest of an embedding profile published by JARVIS Watchtower, in place of {@link #model()}: it brings its model
         * and the dimension of its vectors (VEC-11).
         */
        Optional<String> profileManifest();

        /** Engine version that names the space of the vectors. */
        String referenceVersion();

        /** Other engine versions qualified as giving the same space: qualified by hand, with the witness script. */
        Optional<Set<String>> equivalentVersions();
    }

    /** Load limits. */
    interface Admission {
        /** Requests the engine runs at the same time, all applications together. */
        int active();

        /** Requests an application may have waiting, unless {@link Application#queued()} replaces it. */
        int queued();

        /** Requests an application may have admitted per hour, unless {@link Application#hourlyQuota()} replaces it. */
        int hourlyQuota();

        Duration maxWait();

        Duration maxTotal();

        /** Time a client has to send its whole body, before any admission. */
        Duration bodyTimeout();
    }

    /** Largest bounds a usage of the generation may declare, all applications together. */
    interface Generation {

        /** Longest {@link Usage#maxTotal()}: another application may wait that long behind one request. */
        Duration maxTotalCeiling();

        /** Largest {@link Usage#maxOutputLength()}. */
        int maxOutputLengthCeiling();
    }

    /** Published profiles the server serves. */
    interface Profiles {

        /**
         * Statuses of the profiles served, separated by commas: {@code experimental}, {@code candidate}, {@code stable} or
         * {@code deprecated}. Without it, no route can name a manifest (PID-01).
         */
        Optional<Set<String>> admittedStatuses();
    }

    /** One calling application. */
    interface Application {
        String token();

        /**
         * Second valid token, for the time of a replacement (JET-01), whose value is {@code null} when the key is absent.
         * Two faulty keys must stop the start-up (JET-03): one without a value, which an {@link Optional} would read as absent,
         * and one whose expression does not resolve, whose value is {@code null} as well but not its raw value.
         */
        ConfigValue nextToken();

        /** Rights of the application, among {@link Operations#OFFERED}. Without any, each of its requests is refused. */
        Optional<Set<String>> operations();

        /** Tells an absent key from one that names no operation, which {@link #operations()} reads the same way (CFG-02). */
        @WithName("operations")
        ConfigValue declaredOperations();

        /** Replaces {@link Admission#queued()} for this application. */
        OptionalInt queued();

        /** Replaces {@link Admission#hourlyQuota()} for this application. */
        OptionalInt hourlyQuota();

        /** Routes of the generation, by usage. Without any, every generation of the application is refused. */
        Map<String, Usage> generation();
    }

    /** Route of one usage of an application: a base model with its bounds, or a profile manifest, never both. */
    interface Usage {

        /** Base model, called with the instruction of the application. */
        Optional<String> model();

        /** Manifest of a profile published by JARVIS Watchtower: it brings its model, its prompt strategy and its bounds. */
        Optional<String> profileManifest();

        /** Context of a base model, {@link Engine#contextTokens()} when absent. */
        OptionalInt contextTokens();

        /** Output bound of a base model, {@link Engine#outputTokens()} when absent. */
        OptionalInt outputTokens();

        /** Total time of a request, {@link Admission#maxTotal()} when absent. */
        Optional<Duration> maxTotal();

        /** Longest output in code points, {@link OutputCheck#COMMON_OUTPUT_LENGTH} when absent. */
        OptionalInt maxOutputLength();
    }
}
