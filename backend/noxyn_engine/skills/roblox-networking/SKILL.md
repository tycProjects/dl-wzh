---
name: roblox-networking
description: "Designs efficient, ordered, secure client-server communication in Roblox with RemoteEvents, RemoteFunctions, UnreliableRemoteEvents, attributes, and replication-aware patterns. Use when adding or changing remotes, syncing state to clients, reducing network traffic, or debugging desync and lag."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: deep
  domain: "Roblox & Games"
---

# Roblox Networking

## Core moves
- Write a **remote contract** before coding: name, direction, payload shape, validation owner, frequency. Keep it in a single module or doc.
- Create remotes on the server at startup (in a `Remotes` folder under `ReplicatedStorage`); clients `WaitForChild` them.
- `RemoteEvent` for fire-and-forget; `RemoteFunction` only client->server and only when a reply is truly needed (add timeouts on your side).
- Send **intent** upstream, **state deltas** downstream. Do not replicate every frame; batch and send at a fixed tick.
- `UnreliableRemoteEvent` for high-frequency, loss-tolerant data (cosmetic effects, aim direction). Its payload limit is small; verify the current limit in docs.
- Use Attributes or ValueObjects for low-rate state clients should observe (they replicate automatically); use remotes for events.
- Target recipients: `FireClient` for one player; loop only over relevant players instead of `FireAllClients` when the data is local.

## Gotchas
- Ordering is guaranteed per remote, not across different remotes: do not assume event A on remote 1 arrives before event B on remote 2.
- Players can join mid-session: send a full-state snapshot on join, then deltas.
- Clients see only what is replicated; with `StreamingEnabled`, referenced instances may not exist on the client yet. Send IDs/names and let the client resolve them.
- Large tables serialize and replicate slowly. Strip unneeded fields; send enums/ints instead of long strings.
- Client prediction needs server reconciliation; the server's answer wins.
- Never expose server-only data (other players' private info, server config) over a broadcast remote.

## Verify
Use Studio's incoming/outgoing replication lag settings and a multi-client local server. Watch `Developer Console > Network` for KB/s per remote. Confirm a late joiner converges to the same state as existing players.
