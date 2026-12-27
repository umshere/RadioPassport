# Keeper cost model · USD · 12 December 2026

**Start with a $0 incremental external-spend prototype.** Implement against the five fixtures, deterministic choices, existing art and fake responses. Use existing tools within their current entitlements. No billing change, top-up, credit purchase or paid batch is included in the handoff. All amounts below are proposed allowances or modeled usage. No invoices, subscription balances, production traffic or current quotas were inspected.

[Change assumptions in the calculator](calculator.html). The numbers separate running Elsewhere from using Claude, Grok and Codex to build it.

## What the original allowances buy

| Item | Original allowance | Work behind the number | How to keep spend down |
|---|---:|---|---|
| Offline classification | $5–15 once | Tag stations, spot-check languages and speech format, correct prompts and rerun changed rows. One 10,000-station pass projects to $1.07, three to $3.21 and a 100,000-station pass to $10.70. | Start with curated IDs and 200 diverse records. Deduplicate URLs and cache by source and vocabulary version. Review before scaling. No reclassification per listener. |
| Destination illustrations | $25–100 once | Proposed cap for five approved scenes at $5–20 each **including iterations**, common day/night colour treatments and compressed exports. This is an art direction allowance, not a vendor quote or a price per AI image. | First use the existing skyline system and neutral fallback. Test Kochi and Doha alone for $0 with existing tools, or $10–40 as a separate two-city option within the five-city envelope. Require licensed sources and phone-size review. |
| Additional AI | $10–25/month | Typed intent and a limited number of optional notebook replies, plus test traffic. At the base assumptions about 65,789–164,473 requests fit that range before retries. | Known buttons, clocks, return, saved trips and transport cost zero inference. No generation on every play. Keep a separate development allowance inside the cap. |
| Added infrastructure | $0–20/month | Incremental endpoint execution, asset delivery, aggregate counters and a shared budget guard if existing capacity is insufficient. No new database required for local memory. | Measure current headroom before adding services. Five 100 KB scenes are about 0.5 MB per rendition set. 20,000 uncached single-scene views transfer about 2 GB. Audio continues directly from stations. |
| **Full planned reserve** | **$30–115 once** | $5–15 plus $25–100 | Do not add the smaller pilot alternatives a second time. |
| **Monthly reserve** | **$10–45/month** | $10–25 plus $0–20 | $50 is an optional proposed limit with $5 headroom over the upper reserve, not an existing limit. |

With the entire original reserve, month one is **$40–160**, the first 90 days **$60–250**, and year one **$150–655** at unchanged volume. These totals exclude taxes, existing hosting and coding subscriptions, labour, review time, paid search, weather, voice, tracking services and overages. They are planning arithmetic, not a promise that any scale fits. A later artwork expansion or reclassification is a new one-time decision.

## Unit economics

- [TypeSafe pricing](https://typesafe.ai/pricing) lists $0.042 per million input tokens and free output. [Billing](https://help.typesafe.ai/articles/5187202169-how-much-does-jev-cost) uses prepaid credit. Usage cost may differ from the amount needed to fund an account.
- The [project’s 200-station run](../station-labels-wave1.md) used 509,669 input tokens. Multiply stations by 2,548.345 × $0.042 / 1,000,000. The historical run would be $0.0214 at today’s rate. Each tenfold increase in prompt size multiplies that component tenfold. Verify the actual provider usage field on a measured sample.
- [Google’s deprecation notice](https://aistudio.google.com/docs/deprecations#gemini-2.5-flash-models) says requests to the code default gemini-2.5-flash moved to gemini-3.5-flash-lite on December 1. [Standard prices](https://aistudio.google.com/docs/pricing#gemini-3.5-flash-lite) are $0.30 per million input and $2.50 per million billed output tokens including thinking. Confirm production overrides, route, API parameters and actual tier before changing anything. Keep the current free-tier arrangement unless the owner chooses otherwise. Paid-equivalent estimates allow comparison.
- [Vercel CDN usage](https://vercel.com/docs/manage-cdn-usage) depends on plan, transfer, requests and region. Inspect the actual current plan before predicting an invoice. Measure incremental requests and response bytes rather than assigning the full existing site bill to this feature.

Assume 20 requests per active listener monthly, every request using 1,000 Jev input tokens, and 20% additionally using 1,000 Gemini input and 100 billed output. Estimated mean cost = $0.000042 + 0.20 × $0.00055 = **$0.000152 per request**. A deterministic request can skip both providers. Do not add routine background jobs to this estimate without counting them.

| Monthly listeners | Requests | Jev only | Jev + 20% writing | Write every time |
|---:|---:|---:|---:|---:|
| 100 | 2,000 | $0.08 | $0.30 | $1.18 |
| 1,000 | 20,000 | $0.84 | $3.04 | $11.84 |
| 5,000 | 100,000 | $4.20 | $15.20 | $59.20 |
| 10,000 | 200,000 | $8.40 | $30.40 | $118.40 |
| 100,000 | 2,000,000 | $84.00 | $304.00 | $1,184.00 |

**Decision point.** At 10,000 listeners the base case already exceeds the $25 model allowance. With $20 extra infrastructure it reaches $50.40. Drop the writing share to 10% and inference falls to $19.40. If replies instead use 500 billed output tokens, the 20% case rises to $70.40. Measure prompt lengths, reasoning, retries, failures and fallbacks by provider before treating these as unit costs.

## Proposed controls and trade-offs

1. Begin local-only. After separate authorization for live spend, consider a ceiling of $5 for the initial offline job, $25 monthly for incremental AI including development, and $20 for incremental infrastructure. The $15 batch and $100 art ceilings in the full reserve are expansion options. No auto-recharge change. No account or pricing change is part of the prototype.
2. Meter server-side by environment, provider and day in aggregate. Reserve worst-case input and output before a paid call using an atomic shared counter, settle against observed usage and count retries. Treat unresolved timeouts conservatively. With no reliable shared guard use free rules and templates. Never expose keys or listening history in logs.
3. At 50% report a month-end projection. At 80% suppress optional writing. At the AI ceiling use rules and reviewed copy only. Protect radio, existing navigation and explicit Return. Infra alerts require their own provider settings and review. An app counter alone cannot enforce the entire hosting bill.
4. Track coding labour separately. A high-level planning range is 17–31 person-days across the originally proposed core build and refinement, not a fixed quote for every later story. At six focused hours/day this is 102–186 hours. Using $50/hour purely as an example yields $5,100–9,300 of labour value. AI-assisted delivery can change those numbers substantially. Do not multiply parallelism into guaranteed savings. Track actual human review hours, tokens, subscription headroom and failed runs after the pilot.
5. Suggested first checkpoint is one working vertical slice with mocks. Allow roughly 1–2 focused days for the contract, 2–4 for concurrent client and matching work, and 1–3 for integration and device QA. This 4–9 working-day estimate covers the first slice only and assumes available agents, hardware and no large player rewrite. Reforecast after the integrated return and failure tests. K19 and full art production need their own estimate.
