---
name: game-economy
description: "Balances game currencies, sources, sinks, progression pacing, trading, and anti-inflation controls using simulation and telemetry. Use when designing or tuning virtual currencies, shops, drop rates, crafting, upgrades, trading, or when players have too much or too little currency."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: deep
  domain: "Roblox & Games"
---

# Game Economy

## Core moves
- Map **faucets** (sources) and **sinks** per currency; make net flow slightly positive early and balanced long-term.
- Define the target pacing: how long should a typical player take to reach each milestone? Price items from that pacing.
- Separate soft currency (earned) from premium currency (purchased) with clear conversion rules; avoid convertibility that enables exploits.
- Model it in a spreadsheet or small simulation (Monte Carlo for drops) before shipping; test extremes (grinder, casual, whale, exploiter).
- Add sinks that feel like value (upgrades, cosmetics, prestige), not punishment.
- Trading: add duplication protections, trade limits, and logging; watch for market manipulation.
- All economic changes happen on the server; log every grant and spend with source tags for audits.

## Gotchas
- Inflation from unchecked faucets; deflation that blocks new players.
- Rare-drop odds that are unclear or unfair; follow platform policy on disclosure.
- Duplicate grants from retries (see idempotency in `payments-commerce` and `roblox-monetization`).
- Balance patches that invalidate players' prior investment without compensation.

## Verify
Simulate 1,000+ players over the full progression and compare to the target pacing; check telemetry after launch for currency per player, sink usage, and outliers.
