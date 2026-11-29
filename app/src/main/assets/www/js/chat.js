import { formatTime24h } from "./utils.js";
import { queueOutboxMessage, getOutboxMessages, removeOutboxMessage } from "./storage.js";

export async function fetchConversations(apiBaseUrl, token) {
  const res = await fetch(`${apiBaseUrl}/api/chats`, {
    headers: { Authorization: `Bearer ${token}` }
  });
  const data = await res.json();
  return data.success ? data.data : [];
}

export function renderConversations(container, conversations, onOpenConv) {
  if (!conversations.length) {
    container.innerHTML = `<div class="glass-card"><p class="text-muted">Belum ada percakapan. Tekan tombol + untuk memulai chat real-time.</p></div>`;
    return;
  }
  container.innerHTML = conversations.map((c) => {
    const title = c.group_name || `Percakapan ${String(c.id).slice(0, 6)}`;
    const preview = c.last_message ? c.last_message.content : "Belum ada pesan";
    const timeStr = c.last_message ? formatTime24h(c.last_message.created_at) : "";
    return `
      <div class="conv-item" data-conv-id="${c.id}">
        <div>
          <strong>${title}</strong>
          <div class="text-muted">${preview}</div>
        </div>
        <span class="text-muted">${timeStr}</span>
      </div>
    `;
  }).join("");

  container.querySelectorAll(".conv-item").forEach((el) => {
    el.addEventListener("click", () => onOpenConv(el.dataset.convId));
  });
}

export async function sendRealtimeMessage(apiBaseUrl, token, payload) {
  const clientMsgId = payload.clientMsgId || `msg_${Date.now()}_${Math.random().toString(36).slice(2, 8)}`;
  const body = { ...payload, clientMsgId };

  try {
    const res = await fetch(`${apiBaseUrl}/api/chats/${payload.conversationId}/messages`, {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        Authorization: `Bearer ${token}`
      },
      body: JSON.stringify(body)
    });
    const data = await res.json();
    if (!res.ok || !data.success) throw new Error("SEND_FAILED");
    return { status: "sent", message: data.data };
  } catch {
    await queueOutboxMessage(body);
    return { status: "queued", message: { ...body, created_at: new Date().toISOString() } };
  }
}

export async function flushOutboxQueue(apiBaseUrl, token) {
  const queued = await getOutboxMessages();
  for (const item of queued) {
    try {
      const res = await fetch(`${apiBaseUrl}/api/chats/${item.conversationId}/messages`, {
        method: "POST",
        headers: {
          "Content-Type": "application/json",
          Authorization: `Bearer ${token}`
        },
        body: JSON.stringify(item)
      });
      if (res.ok) {
        await removeOutboxMessage(item.clientMsgId);
      }
    } catch {
      break;
    }
  }
}
