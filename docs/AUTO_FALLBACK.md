# Auto Fallback

Tein AI v2.4.0 adds an optional model failover chain.

## Default primary model

- Gemini `gemini-3.5-flash` — first choice for fast responses.

## Fallback order

1. Groq `openai/gpt-oss-20b`
2. OpenRouter `nvidia/nemotron-3.5-lightning:free`
3. Groq `openai/gpt-oss-120b`
4. OpenRouter `google/gemma-4-31b-it:free`
5. Gemini `gemini-3.8-flash`
6. OpenRouter `openrouter/free` — final free-router fallback

The order is stored locally and can be changed in **Kelola API & Model → Auto Fallback**.

## Activation and provider keys

Auto Fallback is off by default. When enabled, the app reads the API key for each provider from its encrypted local store. A target without a saved provider key is skipped. Add a key for Gemini, Groq and/or OpenRouter in Kelola API & Model to make those providers available to the fallback chain.

## When failover happens

The app tries the next target after provider rate limits or quota errors (HTTP 429), insufficient billing/credit (402), authentication errors on that provider (401/403; other providers are still tried), unavailable model/endpoints (404), transient server errors (408/5xx), network I/O failures, and context/token-size errors when the provider reports them.

A failure that happens after partial output is handled by passing the original conversation, the partial assistant response, and a continuation instruction to the next model. New output is appended to the partial answer so already-received text is kept. The app does not retry indefinitely: it iterates through the configured list once, and skips the rest of a provider after a key/billing rejection.

## Cost and availability

- Gemini 3.5 Flash is listed on Google's Gemini API Free Tier, subject to quota and model availability.
- OpenRouter Nemotron 3.5 Lightning `:free`, Gemma 4 31B `:free`, and `openrouter/free` are free endpoints, but are rate-limited and may be unavailable temporarily.
- Groq's GPT-OSS models are supported by the Groq API, but Groq documentation displays per-token pricing. Depending on account/plan, these fallback attempts may incur charges. Auto Fallback does not bypass provider billing or quotas.

## Safety and limitations

Fallback uses the API keys already entered by the user; it does not fetch public keys or create new provider accounts. The active provider/model is shown in the chat status banner after a switch. Model availability, response quality, speed and quota are controlled by each provider and cannot be guaranteed by the app.
