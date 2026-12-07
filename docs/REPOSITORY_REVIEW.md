# Repository review and integration decisions

This document records the useful ideas reviewed for Tein AI and what was or was not brought into the Android app. The review is based on the repositories' current README files, visible repository structure and selected skill/documentation files. It is not a full security audit of every commit or dependency.

## Integrated or adapted

| Source | Useful idea | Tein AI treatment |
|---|---|---|
| [google-gemini/gemini-skills](https://github.com/google-gemini/gemini-skills) and the Tein fork | Provider-specific API guidance, streaming, multimodal support, model-aware development | Added safe built-in **Gemini API Engineer** skill guidance. The app also discovers available Gemini models from the provider API instead of relying only on a fixed list. No CLI or executable skill code is bundled. |
| [OpenRouterTeam/awesome-openrouter](https://github.com/OpenRouterTeam/awesome-openrouter) | OpenRouter-compatible app ecosystem and model selection | Added live OpenRouter model discovery through its public models endpoint. |
| [mnfst/awesome-free-llm-apis](https://github.com/mnfst/awesome-free-llm-apis) | A catalogue of providers, compatibility styles, endpoint patterns and free-tier caveats | Used as a design reference for dynamic provider/model discovery. No third-party provider or free-tier entitlement is promised; providers can change limits and terms. |
| [groq/groq-appgen](https://github.com/groq/groq-appgen) | Iterative feedback, history and safety-aware generation patterns | Kept the useful product concepts: chat history, editable user prompts, provider selection and visible errors. The web app and its Next.js stack are not included. |
| [anse-app/chatgpt-demo](https://github.com/anse-app/chatgpt-demo) | Minimal chat composition and API-key configuration | Used as a conceptual reference for a compact chat workflow. No web app runtime is bundled. |
| [lencx/ChatGPT](https://github.com/lencx/ChatGPT) | ChatGPT-like desktop interaction model | Used only as visual/product reference for the drawer, history and clean chat layout; no desktop code is bundled. |
| [openai/openai-cookbook](https://github.com/openai/openai-cookbook) | General API integration examples and error-handling patterns | Reference only. It documents OpenAI APIs and Python examples, not a runtime dependency for Gemini/Groq/OpenRouter. |
| [shadcn-ui/ui](https://github.com/shadcn-ui/ui) | Composable component design and accessible defaults | Design principles only. React/Tailwind components are not Android Compose components. |
| [google-gemini/gemini-cli](https://github.com/google-gemini/gemini-cli) | Slash-command, context and agent workflow ideas | Reference only. It is a terminal coding agent, not an Android library. |

## Not integrated

| Source | Reason |
|---|---|
| [Tein-pixel/XGPT-WormGPT](https://github.com/Tein-pixel/XGPT-WormGPT) | Excluded. Its README promotes harmful and illegal use cases, credential theft, phishing, malware and destructive cyber activity. Its jailbreak/persona text is not suitable for a safe general-purpose chatbot. |
| [dan1471/FREE-openai-api-keys](https://github.com/dan1471/FREE-openai-api-keys) | Excluded. Publicly shared API keys are not a legitimate source of credentials; they may be fake, exposed, revoked or used without authorization. Tein AI accepts only API keys obtained by the user from the relevant provider. |
| [Anil-matcha/Uncensored-AI-API](https://github.com/Anil-matcha/Uncensored-AI-API) | Excluded from runtime integration. It documents a third-party reduced-refusal/abliterated model service. The app stays with its configured Gemini, Groq and OpenRouter providers. |

## Model discovery

The model picker can refresh the available model IDs directly from the selected provider:
- Gemini: `GET /v1beta/models`, filtered to models advertising `generateContent`.
- Groq: `GET /openai/v1/models`.
- OpenRouter: `GET /api/v1/models?output_modalities=text`.

The app keeps manual model-ID entry as a fallback. A model appearing in a provider's catalogue does not guarantee that the user's account has access to it or that it supports every modality. The app must still report provider errors such as unavailable models, rate limits and invalid credentials.

## Skill model

Skills in this version are prompt instructions saved locally, not executable plugins. The app ships with three curated starting skills: Gemini API Engineer, Android Kotlin Reviewer and Study Tutor. Users can also create their own prompt skills. No third-party plugin scripts, shell tools or arbitrary code are downloaded or executed.

## Credentials

API keys are entered by the user and encrypted locally with Android Keystore (AES-GCM). Keys from public repositories are never imported. Do not commit API keys, OAuth client secrets or user data to this repository.

## Known boundaries

- Google Sign-In requires the user's OAuth Web Client ID and Android OAuth configuration. The app does not ship with a hard-coded client secret or backend identity service.
- Binary file attachments are not stored permanently in chat history in this initial version; users may need to reselect them after restarting the app.
- Gemini, Groq and OpenRouter have different model capabilities. Image/PDF support depends on the selected provider/model and is not universal.
- The current app stores conversation history locally; it does not synchronize conversations across devices.
