---
name: game-design
description: "Designs engaging, understandable game loops with fair progression, clear feedback, and testable hypotheses. Use when planning or critiquing a game's core loop, onboarding, progression, difficulty, rewards, retention mechanics, or when a game feels confusing, grindy, or boring."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: deep
  domain: "Roblox & Games"
---

# Game Design

## Core moves
- Define the **core loop** (action, response, feedback, reward, next goal) and make one loop delightful before adding systems.
- **Onboarding:** teach by doing in the first minutes; one new concept at a time; make the first reward fast.
- **Progression:** short, medium, and long goals; visible next step; rewards that change play, not just numbers.
- **Feedback ("juice"):** immediate visual, audio, and haptic response to every meaningful action.
- **Difficulty and fairness:** make losses understandable and avoidable; avoid unreadable randomness.
- Write design hypotheses ("players will understand X within 2 minutes") and **playtest** with observers who do not coach; note confusion points and drop-off.
- Metrics: tutorial completion, D1/D7 retention, session length, progression funnel; use them to find questions, then watch players to find answers.

## Gotchas
- Features that add complexity without deepening the core loop.
- Grind and manipulative timers/streak pressure used as a substitute for fun.
- Designing for yourself: expert knowledge hides onboarding gaps.
- Balance changes without data or playtest; unreadable UI during action.

## Verify
Run a playtest script with 3-5 fresh players; capture where they get stuck and what they say they want to do next; adjust and re-test.
