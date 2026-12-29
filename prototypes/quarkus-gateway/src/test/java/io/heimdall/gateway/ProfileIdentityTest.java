package io.heimdall.gateway;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.heimdall.gateway.domain.EngineVersion;
import io.heimdall.gateway.domain.ModelProfile;
import io.heimdall.gateway.domain.ModelProfile.Qualification;
import io.heimdall.gateway.domain.ProfileStatus;
import io.heimdall.gateway.domain.PromptStrategy;
import io.heimdall.gateway.domain.RuntimeRule;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/** Identity of a published profile, judged without an engine: status, runtime digest and engine version (PID-01 to PID-03). */
class ProfileIdentityTest {

    private static final String DIGEST = TestProfiles.DIGEST;

    @Test
    void PID_01_readsTheStatusesTheOperatorAdmits() {
        assertEquals(EnumSet.of(ProfileStatus.EXPERIMENTAL, ProfileStatus.STABLE), ProfileStatus.admitted(List.of("experimental", " stable ")));
        assertEquals(EnumSet.of(ProfileStatus.CANDIDATE, ProfileStatus.DEPRECATED), ProfileStatus.admitted(List.of("candidate", "deprecated")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"design", "retired", "inconnu", "", "Experimental", "EXPERIMENTAL"})
    void PID_01_S3_refusesAListThatAdmitsAStatusNeverServedOrUnknown(String status) {
        assertThrows(IllegalArgumentException.class, () -> ProfileStatus.admitted(List.of("experimental", status)));
        assertThrows(IllegalArgumentException.class, () -> ProfileStatus.admitted(List.of(status)));
    }

    @Test
    void PID_01_refusesAnEmptyList() {
        assertThrows(IllegalArgumentException.class, () -> ProfileStatus.admitted(List.of()));
    }

    @Test
    void PID_01_S1_S2_servesAnAdmittedStatusOnly() {
        ModelProfile profile = TestProfiles.embedded("essai", "essai:0.1.0", 4_096, 256);
        assertDoesNotThrow(() -> profile.requireAdmitted(EnumSet.of(ProfileStatus.EXPERIMENTAL, ProfileStatus.STABLE)));
        assertEquals("The status experimental of the profile essai 0.1.0 is not admitted", assertThrows(IllegalStateException.class,
                () -> profile.requireAdmitted(EnumSet.of(ProfileStatus.STABLE))).getMessage());
        assertDoesNotThrow(() -> ModelProfile.base("local:7b", 8_192, 400).requireAdmitted(Set.of()), "a base model has no status");
    }

    @Test
    void PID_02_S1_acceptsTheDeclaredDigestWholeOrByItsPrefix() {
        assertTrue(qualified(DIGEST, null).runsDigest(DIGEST));
        assertTrue(qualified(DIGEST.substring(0, 12), null).runsDigest(DIGEST));
    }

    @Test
    void PID_02_S2_refusesAnotherDigestAndAnUnreadableOne() {
        String neighbour = DIGEST.substring(0, 11) + (DIGEST.charAt(11) == '0' ? '1' : '0') + DIGEST.substring(12);
        for (String declared : List.of(DIGEST, DIGEST.substring(0, 12))) {
            Qualification qualified = qualified(declared, null);
            assertFalse(qualified.runsDigest(neighbour));
            assertFalse(qualified.runsDigest(""));
            assertFalse(qualified.runsDigest(DIGEST.substring(0, 12)), "the engine gives a whole digest");
            assertFalse(qualified.runsDigest(DIGEST.toUpperCase(java.util.Locale.ROOT)));
        }
        String last = DIGEST.substring(0, 63) + (DIGEST.charAt(63) == '0' ? '1' : '0');
        assertFalse(qualified(DIGEST, null).runsDigest(last));
    }

    @Test
    void PID_02_neverTakesAnUndeclaredDigestForAConformingOne() {
        assertFalse(new Qualification(ProfileStatus.STABLE, Optional.empty(), Optional.empty()).runsDigest(DIGEST));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"0a109f422b4", "0A109F422B47", "0a109f422b4g", "sha256:0a109f422b47", " 0a109f422b47"})
    void PID_02_refusesADigestThatIsTooShortOrNotHexadecimal(String declared) {
        assertFalse(Qualification.isDigest(declared));
        if (declared != null) {
            assertThrows(IllegalArgumentException.class, () -> qualified(declared, null));
        }
    }

    @Test
    void PID_02_boundsTheLengthOfADigest() {
        assertTrue(Qualification.isDigest(DIGEST.substring(0, 12)));
        assertTrue(Qualification.isDigest(DIGEST));
        assertFalse(Qualification.isDigest(DIGEST + "0"));
        assertFalse(Qualification.isWholeDigest(DIGEST.substring(0, 63)));
        assertFalse(Qualification.isWholeDigest(null));
        assertTrue(Qualification.isWholeDigest(DIGEST));
    }

    /** Compared number by number: as texts, 0.9.0 would follow 0.31.2. */
    @ParameterizedTest
    @CsvSource({"0.31.2,0.31.2,true", "0.31.3,0.31.2,true", "0.32.0,0.31.9,true", "1.0.0,0.99.99,true", "0.31.10,0.31.9,true",
            "0.9.0,0.31.2,false", "0.31.1,0.31.2,false", "0.30.9,0.31.2,false", "0.99.99,1.0.0,false",
            "0.31.2-rc1,0.31.2,false", "0.31.2+local,0.31.2,false", "0.31.3-rc1,0.31.2,true", "0.31.2,0.31.2-rc1,true",
            "0.31.2-rc1,0.31.2-rc1,true", "0.31.2-rc2,0.31.2-rc1,false", "0.31.1,0.31.2-rc1,false"})
    void PID_03_comparesTheVersionsNumberByNumber(String engine, String minimum, boolean accepted) {
        assertEquals(accepted, qualified(DIGEST, minimum).runsEngine(engine));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"0.31", "0", "0.31.2.1", "v0.31.2", "0.31.x", "0.31.2 ", "0.31.2-", "0.31.1234567890", "-1.0.0", "0.31.2-é"})
    void PID_03_neverTakesAnUnreadableVersionForAConformingOne(String engine) {
        assertTrue(EngineVersion.parse(engine).isEmpty());
        assertFalse(qualified(DIGEST, "0.0.1").runsEngine(engine));
    }

    @Test
    void PID_03_S3_acceptsAnyEngineWithoutADeclaredVersion() {
        assertTrue(qualified(DIGEST, null).runsEngine("0.0.1"));
        assertTrue(qualified(DIGEST, null).runsEngine("illisible"));
    }

    @Test
    void PID_05_namesAPublishedProfileAndNoBaseModel() {
        assertEquals(Optional.of("essai@0.1.0"), TestProfiles.embedded("essai", "runtime-discret", 4_096, 256).label());
        assertEquals(Optional.empty(), ModelProfile.base("local:7b", 8_192, 400).label());
        assertThrows(IllegalArgumentException.class,
                () -> new ModelProfile("p", "1", "m", new RuntimeRule(PromptStrategy.EMBEDDED, 512, 10), null));
    }

    private static Qualification qualified(String digest, String minimum) {
        return new Qualification(ProfileStatus.EXPERIMENTAL, Optional.of(digest),
                Optional.ofNullable(minimum).map(text -> EngineVersion.parse(text).orElseThrow()));
    }
}
