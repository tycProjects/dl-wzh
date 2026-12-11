---
name: roblox-monetization
description: "Implements Roblox purchases correctly and ethically: developer products, game passes, receipt processing, idempotent grants, and transparent offers. Use when adding or debugging Robux purchases, ProcessReceipt, game passes, subscriptions, premium perks, or paid random items."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: deep
  domain: "Roblox & Games"
---

# Roblox Monetization

## Core moves
- Exactly **one** `MarketplaceService.ProcessReceipt` callback for the whole game, on the server.
- Make it idempotent: look up `receiptInfo.PurchaseId`; if already granted, return `Enum.ProductPurchaseDecision.PurchaseGranted`. Grant, **persist the grant and PurchaseId durably**, then return `PurchaseGranted`. On any failure return `NotProcessedYet` so Roblox retries.
- Client prompt-finished signals (`PromptProductPurchaseFinished`, `PromptGamePassPurchaseFinished`) are UI hints only. Never grant from the client signal.
- Game passes: verify with `UserOwnsGamePassAsync` on the server (cache the result per player; refresh after a purchase signal).
- Keep prices and product IDs in server config; the client displays names/prices fetched via `MarketplaceService:GetProductInfo`.
- Handle the player leaving mid-purchase: the receipt can arrive later; grant on next join if the player is not present.

## Gotchas
- Returning `PurchaseGranted` before the data is saved risks lost purchases when a server crashes.
- Duplicate grants happen when the same receipt is retried and the handler is not idempotent.
- Paid random rewards and other regulated mechanics are subject to Roblox policy (for example odds disclosure and age rules). Read the current policy before shipping; verify in docs.
- Avoid pressure tactics aimed at children (fake scarcity, confusing currency conversion). Make what the player gets obvious before they pay.

## Verify
Test in Studio with purchase prompts: success, cancel, retry after simulated save failure, duplicate receipt, leave-before-grant. Confirm one grant per `PurchaseId`.
