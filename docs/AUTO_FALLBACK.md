# Auto Fallback · Tein AI 3.0.0

Auto Fallback only uses model routes with a documented $0 API tier. It never switches automatically to paid Groq, OpenAI, or OpenRouter models. DeepSeek V4.1 Flash 1017 remains selectable in the OpenRouter model catalog under `deepseek/deepseek-v4.1-flash-1017`, but it is paid and is not an Auto Fallback route.

## Free-tier fallback order

1. Gemini `gemini-3.8-flash` — latest standard free-tier Flash model.
2. Gemini `gemini-3.6-flash` — previous-generation free-tier Flash model.
3. OpenRouter `nvidia/nemotron-3-ultra-550b-a55b:free` — long-context reasoning, planning and coding.
4. OpenRouter `baidu/ernie-5.5-flash-preview:free` — fast coding/agent preview model.
5. OpenRouter `nvidia/nemotron-3.5-super-vl:free` — multimodal text/image/document model.
6. OpenRouter `nvidia/nemotron-3.5-lightning:free` — high-throughput chat model.
7. OpenRouter `nvidia/nemotron-3-nano-omni-30b-a3b-reasoning:free` — multimodal lightweight route.
8. OpenRouter `recursive/flint-v1.1:free` — coding-agent specialist.
9. OpenRouter `google/gemma-4-26b-a4b-it:free` — general multimodal assistant.
10. Gemini `gemini-3.5-flash`.
11. Gemini `gemini-3.5-flash-lite`.
12. Gemini `gemini-3-flash-preview`.
13. OpenRouter `openrouter/free` — last free-model router.

The picker refreshes the provider's live model endpoint. Gemini choices are restricted to models documented with $0 Standard input/output and must also appear in the user's API model endpoint. OpenRouter choices require an ID ending in `:free`, zero input/output prices, text input/output support and a chat-compatible model type. Decision-only, tool-call-only, embedding, reranking, transcription, audio and image-generation endpoints are excluded.

## Billing and free-tier limits

- Gemini Free Tier offers no-cost input/output on selected models, subject to Google's account-specific model availability and quota.
- OpenRouter `:free` endpoints are $0 per token, but limited to 20 requests/minute and 50 requests/day on the free tier. Failed attempts also count toward the daily limit. Some no-cost models without the `:free` suffix can still require a funded balance, so Tein AI excludes them.
- Groq GPT-OSS API models are billed per token and are not part of free Auto Fallback.
- OpenAI API billing is separate from ChatGPT. A ChatGPT Free plan does not automatically include API credits; OpenAI models are excluded from free Auto Fallback.
- Tein AI does not generate keys or bypass provider quotas. Only keys entered by the user are used.

## Failover behavior

Each configured free route is attempted at most once per message. The app can continue after rate limits, quota/authentication errors, unavailable models, transient server errors, network failures and context-size errors. A provider with a rejected key is skipped for the remaining attempts.

When a model stops after partial output, the app retains the received text and passes the original conversation plus a continuation instruction to the next model. The app cannot guarantee model uptime, response speed, quality or provider quotas.

## Privacy

API keys are encrypted on the device with Android Keystore. Messages and attachments are sent to the selected AI provider for processing.
