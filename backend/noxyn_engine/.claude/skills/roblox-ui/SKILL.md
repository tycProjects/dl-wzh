---
name: roblox-ui
description: "Builds responsive, accessible Roblox UI that works on phone, tablet, console, and desktop. Use when creating or fixing ScreenGuis, menus, shops, HUDs, inventories, layout constraints, safe areas, gamepad/touch support, or UI that breaks on some devices."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: deep
  domain: "Roblox & Games"
---

# Roblox UI

## Core moves
- Size with **Scale**, constrain with `UIAspectRatioConstraint`, `UISizeConstraint`, `UITextSizeConstraint`; lay out with `UIListLayout`/`UIGridLayout`/`UIPadding` instead of manual offsets.
- Mind device safe areas and the topbar: check `ScreenGui.ScreenInsets` (and legacy `IgnoreGuiInset`) so buttons are not under notches or the Roblox topbar.
- Touch targets at least ~44-48 px effective size; spacing so thumbs do not mis-tap.
- Support all inputs: touch, mouse/keyboard, gamepad (`Selectable`, `SelectionGroup`, default selection). Use `ContextActionService`/`UserInputService` for bindings; detect the preferred input type rather than device name.
- UI scripts render state; they do not decide it. Server-owned values arrive via remotes/attributes; purchases and rewards are server confirmed.
- Animate with `TweenService`; avoid per-frame property writes across many elements.
- Set `ResetOnSpawn = false` for persistent HUDs, and make setup idempotent when it stays true.

## Gotchas
- `TextScaled` without a `UITextSizeConstraint` yields unreadable or huge text. Test long localized strings.
- `ScrollingFrame`: use `AutomaticCanvasSize` with a layout; fixed canvas sizes clip on small screens.
- `CanvasGroup` and heavy gradients/blur cost GPU time on low-end phones.
- Modal UIs must trap focus for gamepad and provide a clear close path on every platform.
- Do not hide critical info in color alone; add icon/text for accessibility.

## Verify
Check Studio's device emulator at phone portrait/landscape, tablet, and 16:9 desktop; test gamepad navigation in a client; confirm no overlap with topbar/safe areas; test with long text and 3 languages if localized.
