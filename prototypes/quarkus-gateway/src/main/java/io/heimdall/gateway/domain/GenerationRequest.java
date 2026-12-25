package io.heimdall.gateway.domain;

/**
 * What an application asks the engine to produce for one of its usages.
 *
 * @param usage name the server policy declares for the application
 * @param instruction instruction of the application, or {@code null} when it sends none
 * @param text text the instruction applies to
 * @param schema schema the answer must follow, or {@code null} for a plain text
 */
public record GenerationRequest(String usage, String instruction, String text, OutputSchema schema) {
}
