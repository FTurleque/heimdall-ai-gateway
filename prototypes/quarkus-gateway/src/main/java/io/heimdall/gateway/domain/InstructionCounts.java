package io.heimdall.gateway.domain;

import java.util.OptionalInt;

/** Tokens the engine counts for the instruction that the runtime of a profile carries. */
public interface InstructionCounts {

    /** Upper bound of the tokens of the instruction of a profile, empty until the engine counted them. */
    OptionalInt tokens(ModelProfile profile);

    /** Has the engine count the instruction of a profile, unless a measure already runs. Returns at once. */
    void request(ModelProfile profile);
}
