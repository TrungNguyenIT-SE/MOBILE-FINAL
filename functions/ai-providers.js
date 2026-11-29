/* global AbortController, setTimeout, clearTimeout */
/* eslint-disable max-len */
export class ProviderError extends Error {
  constructor(code, status, message, {retryAfterMs = null, fallbackEligible = false} = {}) {
    super(message); this.code = code; this.status = status; this.retryAfterMs = retryAfterMs;
    this.fallbackEligible = fallbackEligible;
  }
}

function timeoutSignal(milliseconds) {
  const controller = new AbortController(); const timer = setTimeout(() => controller.abort(), milliseconds);
  return {signal: controller.signal, clear: () => clearTimeout(timer)};
}

function retryAfterMs(response) {
  const seconds = Number(response.headers.get("retry-after"));
  if (Number.isFinite(seconds) && seconds >= 0) return seconds * 1000;
  const reset = Number(response.headers.get("x-ratelimit-reset-requests"));
  return Number.isFinite(reset) && reset >= 0 ? reset * 1000 : null;
}

async function openAiCompatibleRequest(url, token, model, messages, fetchImpl) {
  if (!token || !model) throw new ProviderError("CONFIG_ERROR", 503, "AI provider is not configured");
  const timeout = timeoutSignal(12_000); let response;
  try { response = await fetchImpl(url, {method: "POST", signal: timeout.signal,
    headers: {"Authorization": `Bearer ${token}`, "Content-Type": "application/json"},
    body: JSON.stringify({model, messages, temperature: 0.2, max_tokens: 350})}); }
  catch { throw new ProviderError("NETWORK_ERROR", 503, "AI provider network error", {fallbackEligible: true}); }
  finally { timeout.clear(); }
  if (!response.ok) {
    const fallbackEligible = response.status === 429 || response.status === 498 || response.status >= 500;
    throw new ProviderError(`HTTP_${response.status}`, response.status, "AI provider rejected request",
        {retryAfterMs: retryAfterMs(response), fallbackEligible});
  }
  const payload = await response.json(); const text = payload.choices?.[0]?.message?.content;
  if (!text) throw new ProviderError("INVALID_RESPONSE", 502, "AI provider response is invalid", {fallbackEligible: true});
  return {text, usage: payload.usage || null};
}

export class GroqProvider {
  constructor(env, fetchImpl = fetch) { this.env = env; this.fetchImpl = fetchImpl; }
  generate(messages) { return openAiCompatibleRequest("https://api.groq.com/openai/v1/chat/completions",
    this.env.GROQ_API_KEY, this.env.GROQ_MODEL, messages, this.fetchImpl); }
}

export class CloudflareWorkersAiProvider {
  constructor(env, fetchImpl = fetch) { this.env = env; this.fetchImpl = fetchImpl; }
  generate(messages) {
    if (!this.env.CLOUDFLARE_ACCOUNT_ID || !this.env.CLOUDFLARE_API_TOKEN) {
      throw new ProviderError("CONFIG_ERROR", 503, "Cloudflare AI is not configured");
    }
    const url = `https://api.cloudflare.com/client/v4/accounts/${this.env.CLOUDFLARE_ACCOUNT_ID}/ai/v1/chat/completions`;
    return openAiCompatibleRequest(url, this.env.CLOUDFLARE_API_TOKEN,
        this.env.CLOUDFLARE_AI_MODEL, messages, this.fetchImpl);
  }
}

export async function routeProviders({primary, fallback, messages, circuitStore, now = Date.now(),
  circuitTtlMs = 60_000, shortRetryMs = 1_000, wait = (ms) => new Promise((resolve) => setTimeout(resolve, ms))}) {
  const circuit = await circuitStore.get(); let fallbackReason; let primaryError;
  if (!circuit || Number(circuit.openUntil) <= now) {
    try { const result = await primary.generate(messages); await circuitStore.clear();
      return {...result, provider: "GROQ", fallbackReason: null}; }
    catch (error) {
      primaryError = error;
      if (!(error instanceof ProviderError) || !error.fallbackEligible) {
        return {provider: "RULE_BASED", text: null, usage: null, fallbackReason: error.code || "PRIMARY_ERROR"};
      }
      if (error.status === 429 && error.retryAfterMs != null && error.retryAfterMs <= shortRetryMs) {
        await wait(error.retryAfterMs);
        try { const result = await primary.generate(messages); await circuitStore.clear();
          return {...result, provider: "GROQ", fallbackReason: null}; }
        catch (retryError) {
          primaryError = retryError;
          if (!(retryError instanceof ProviderError) || !retryError.fallbackEligible) {
            return {provider: "RULE_BASED", text: null, usage: null,
              fallbackReason: retryError.code || "PRIMARY_RETRY_ERROR"};
          }
        }
      }
      fallbackReason = primaryError.code || "GROQ_UNAVAILABLE";
      await circuitStore.set({openUntil: now + circuitTtlMs, reason: fallbackReason});
    }
  } else fallbackReason = "GROQ_CIRCUIT_OPEN";
  try { const result = await fallback.generate(messages);
    return {...result, provider: "CLOUDFLARE", fallbackReason}; }
  catch (error) { return {provider: "RULE_BASED", text: null, usage: null,
    fallbackReason: `${fallbackReason || "GROQ_ERROR"}:${error.code || "CLOUDFLARE_ERROR"}`}; }
}
/* eslint-enable max-len */
