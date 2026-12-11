---
name: linux
description: "Operates Linux systems through process, filesystem, permissions, and service fundamentals. Use when troubleshooting servers, systemd units, file permissions, disk/memory/CPU issues, networking, or shell-level diagnostics."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "Languages & Platforms"
---

# Linux

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Diagnose with evidence in this order: `journalctl -u <svc>`, `systemctl status`, `df -h`/`df -i`, `free -m`, `top`/`ps`, `ss -tlnp`.
- File permissions and ownership (including the service's user) cause most 'works as root' failures.
- Do not edit production configs without a backup and a way to roll back; `sudo` only when needed.

## Checklist
- [ ] Least privilege.
- [ ] Ownership.
- [ ] Service logs.
- [ ] Signals.
- [ ] Filesystem capacity.
- [ ] Patching.
- [ ] Backups.

## Common failure modes
- Chmod 777.
- Editing live configs without backup.
- Assuming process manager behavior.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
