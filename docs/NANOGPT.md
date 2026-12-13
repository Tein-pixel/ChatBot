# Nano-GPT provider — Tein AI 3.3.6

## Scope

Tein AI connects to Nano-GPT's subscription-only text-model API. It does not load Nano-GPT's general pay-as-you-go catalogue.

- Model list: `GET https://api.nano-gpt.com/api/subscription/v1/models?detailed=true`
- Streaming chat: `POST https://api.nano-gpt.com/api/subscription/v1/chat/completions`
- Authentication: `Authorization: Bearer <API_KEY>`

Only available model IDs returned by the subscription catalogue can be selected. Tein AI filters model IDs, display names, and descriptions that explicitly advertise uncensored, jailbreak, or adult variants.

## Setup

1. Use a Nano-GPT account with an active Pro subscription.
2. In Nano-GPT API key settings, set the key's Billing mode to **Subscription only**. This prevents requests not covered by the subscription from using account balance.
3. In Tein AI, open **Kelola API & Model**.
4. Choose **Nano-GPT**, paste the API key, and press **Perbarui**.
5. Select a model marked **PRO INCLUDED**, then save.

Do not paste an API key into GitHub, source code, screenshots, or this documentation. Tein AI stores the key with its existing Android Keystore-backed encrypted key manager.

## Billing and limitations

- Subscription-included usage requires an active Nano-GPT Pro subscription. It is not a free API tier for accounts without Pro.
- Included input-token allowances, usage multipliers, and reset timing are controlled by Nano-GPT and may change.
- Keep the key in **Subscription only** mode. The subscription endpoint routes included models, while the key's billing mode protects against uncovered requests using account balance.
- Nano-GPT is not included in Tein AI's free Auto Fallback order.
- Nano-GPT Web Search is not integrated into Tein AI's Web Search toggle in this release.

Official documentation:
- https://docs.nano-gpt.com/introduction
- https://docs.nano-gpt.com/api-reference/endpoint/models
- https://docs.nano-gpt.com/api-reference/endpoint/chat-completion
- https://nano-gpt.com/subscription
