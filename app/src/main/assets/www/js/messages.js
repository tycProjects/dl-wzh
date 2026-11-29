import { formatTime24h } from "./utils.js";

export async function fetchMessages(apiBaseUrl, token, conversationId) {
  const res = await fetch(`${apiBaseUrl}/api/chats/${conversationId}/messages?limit=40`, {
    headers: { Authorization: `Bearer ${token}` }
  });
  const data = await res.json();
  return data.success ? data.data : [];
}

export function renderMessages(container, messages, currentUserId) {
  container.innerHTML = messages.map((m) => {
    const isMine = m.sender_id === currentUserId;
    const statusText = isMine ? " &bull; Terkirim" : "";
    return `
      <div class="msg-bubble ${isMine ? "msg-bubble--out" : "msg-bubble--in"}">
        <div>${m.content || `[${m.msg_type}]`}</div>
        <div class="text-muted" style="font-size:0.68rem;margin-top:4px;">${formatTime24h(m.created_at)}${statusText}</div>
      </div>
    `;
  }).join("");
  container.scrollTop = container.scrollHeight;
}
