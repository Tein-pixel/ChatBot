package com.tein.ai

import io.noties.prism4j.annotations.PrismBundle

/**
 * Generates Prism grammars for the languages used most often in AI answers.
 * The generated locator is created in this package by KAPT.
 */
@PrismBundle(
    include = [
        "clike",
        "python",
        "java",
        "kotlin",
        "javascript",
        "markup",
        "css",
        "json",
        "yaml",
        "sql"
    ],
    grammarLocatorClassName = ".GeneratedGrammarLocator"
)
class PrismGrammarConfig
