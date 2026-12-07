package com.tein.ai;

import io.noties.prism4j.annotations.PrismBundle;

/**
 * Bundles the languages commonly used in AI-generated code blocks.
 */
@PrismBundle(
    includes = {
        "clike",
        "python",
        "java",
        "kotlin",
        "javascript",
        "markup",
        "css",
        "json",
        "yaml",
        "sql",
        "bash"
    },
    grammarLocatorClassName = "com.tein.ai.GeneratedGrammarLocator"
)
public final class PrismGrammarConfig {
    private PrismGrammarConfig() {}
}
