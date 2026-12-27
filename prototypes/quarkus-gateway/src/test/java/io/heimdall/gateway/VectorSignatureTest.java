package io.heimdall.gateway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.heimdall.gateway.domain.EngineIdentity;
import io.heimdall.gateway.domain.VectorPolicy;
import io.heimdall.gateway.domain.VectorProfile;
import io.heimdall.gateway.domain.VectorSignature;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class VectorSignatureTest {

    /** Manifest digest and identifier published in the examples of the contract. */
    private static final String MODEL = "sha256:0a109f422b47e3a30ba2b10eca18548e944e8a23073ee3f3e947efcf3c45e59f";
    private static final String CONTRACT_ID = "sha256:0e74ab8e152a40b29e6cbbf4597011807a7dcde8a7e32615a5750130178fd983";

    @Test
    void composesTheIdentifierPublishedInTheContract() {
        VectorSignature signature = VectorSignature.of(MODEL, 3, "ollama/0.32.0");
        assertEquals(CONTRACT_ID, signature.id());
        assertEquals(1, signature.format());
        assertEquals("l2", signature.normalization());
        assertEquals("raw-1", signature.preparation());
        assertEquals(MODEL, signature.model());
        assertEquals(3, signature.dimension());
        assertEquals("ollama/0.32.0", signature.engine());
    }

    @Test
    void changesIdentifierWhenAnyComposedFieldChanges() {
        String reference = VectorSignature.of(MODEL, 3, "ollama/0.32.0").id();
        assertNotEquals(reference, VectorSignature.of(MODEL.replace("0a10", "0a11"), 3, "ollama/0.32.0").id());
        assertNotEquals(reference, VectorSignature.of(MODEL, 4, "ollama/0.32.0").id());
        assertNotEquals(reference, VectorSignature.of(MODEL, 3, "ollama/0.40.22").id());
        assertTrue(reference.matches("sha256:[0-9a-f]{64}"));
    }

    @Test
    void refusesFieldsOutsideTheContract() {
        assertThrows(IllegalArgumentException.class, () -> VectorSignature.of("nomic-embed-text:latest", 3, "ollama/0.32.0"));
        assertThrows(IllegalArgumentException.class, () -> VectorSignature.of(MODEL, 0, "ollama/0.32.0"));
        assertThrows(IllegalArgumentException.class, () -> VectorSignature.of(MODEL, 3, "ollama"));
        assertThrows(IllegalArgumentException.class, () -> VectorSignature.of(MODEL, 3, "ollama/0.32.0\n"));
        assertThrows(IllegalArgumentException.class, () -> VectorSignature.of(MODEL, 3, "ollama/" + "1".repeat(80)));
    }

    @Test
    void namesTheReferenceVersionOfAnEquivalentEngineAndTheOwnVersionOfAnotherOne() {
        VectorPolicy policy = VectorPolicy.base("embed:latest", "0.32.0", Set.of("0.40.21"));
        assertEquals("ollama/0.32.0", policy.engine(new EngineIdentity("ollama", "0.32.0", MODEL)));
        assertEquals("ollama/0.32.0", policy.engine(new EngineIdentity("ollama", "0.40.21", MODEL)));
        assertEquals("ollama/0.40.22", policy.engine(new EngineIdentity("ollama", "0.40.22", MODEL)));
    }

    @Test
    void refusesAnIncompletePolicyAndAnUnreadableIdentity() {
        VectorProfile profile = TestProfiles.embedding(3, null);
        assertEquals("embed:latest", VectorPolicy.of(profile, "0.32.0", Set.of()).model());
        assertThrows(IllegalArgumentException.class, () -> new VectorPolicy("other:latest", "0.32.0", Set.of(), Optional.of(profile)));
        assertThrows(IllegalArgumentException.class, () -> VectorPolicy.base(" ", "0.32.0", Set.of()));
        assertThrows(IllegalArgumentException.class, () -> VectorPolicy.base("embed:latest", "", Set.of()));
        assertThrows(IllegalArgumentException.class, () -> VectorPolicy.base("embed:latest", "0.32.0", Set.of("a b")));
        assertThrows(IllegalArgumentException.class, () -> new EngineIdentity("ollama", "0.32.0", "0a109f"));
        assertThrows(IllegalArgumentException.class, () -> new EngineIdentity("Ollama", "0.32.0", MODEL));
        assertThrows(IllegalArgumentException.class, () -> new EngineIdentity("ollama", "", MODEL));
    }
}
