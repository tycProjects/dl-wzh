---
name: embedded-iot
description: "Builds connected device software with resource, reliability, and physical-safety constraints. Use when programming microcontrollers, firmware, sensors, MQTT/BLE, OTA updates, or power/memory-constrained systems."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "Languages & Platforms"
---

# Embedded and IoT

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Budget RAM, flash, power, and timing before choosing libraries; use watchdogs and safe OTA with rollback.
- Treat network input as hostile; never ship default credentials.

## Checklist
- [ ] Power budget.
- [ ] Memory.
- [ ] Watchdog.
- [ ] Secure boot.
- [ ] Updates.
- [ ] Protocol validation.
- [ ] Safe failure.

## Common failure modes
- Unsafe firmware update.
- Exposed debug port.
- Assuming stable connectivity.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
