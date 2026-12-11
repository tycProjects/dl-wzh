---
name: e-commerce
description: "Builds product discovery, cart, checkout, inventory, and order lifecycle systems that stay correct under concurrency, with Shopify-aware guidance. Use when designing or fixing a store, catalog, pricing, cart/checkout, inventory, shipping/tax, order states, or conversion funnel, including Shopify themes (Liquid), apps, and Admin API work."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: deep
  domain: "Product & Commerce"
---

# E-commerce

## Core moves
- **Catalog:** stable product/variant IDs, clean titles and attributes, media with alt text, SEO-friendly URLs and structured data.
- **Money:** integer minor units plus currency; compute totals on the server; show taxes/shipping before the last step.
- **Inventory:** reserve on checkout or payment, release on timeout, and never oversell: use atomic updates or platform inventory APIs.
- **Orders:** explicit state machine (created, paid, fulfilled, shipped, delivered, cancelled, refunded); idempotent transitions; audit trail.
- **Checkout:** fewest steps; guest checkout; clear errors; accessible forms; trust signals; mobile first.
- **Post-purchase:** emails, tracking, returns/refunds policy, support paths.
- **Measure the funnel:** view, add to cart, checkout start, purchase; fix the biggest drop-off first.

## Shopify notes
- Themes use Liquid, sections, and blocks; keep logic light and test on mobile. Use the Admin GraphQL API for server-side store changes and Shopify Functions for backend customizations (discounts, validation). Check the current developer docs for API versions, which change regularly.
- Start a new store with a clear niche, 10-30 solid products, accurate shipping/return policies, fast pages, and real product photos before paid traffic.

## Gotchas
- Float prices, rounding differences between display and charge, tax-inclusive vs exclusive confusion.
- Double submission of orders; webhook retries; race between payment and inventory.
- Large unoptimized images, third-party script bloat, and app sprawl slowing the storefront.
- Legal basics: policies, consumer-rights, and privacy/consent for your market (check local rules).

## Verify
Place test orders (success, failed payment, out-of-stock, discount, refund) in test mode; verify totals, emails, and inventory after each.
