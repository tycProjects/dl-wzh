import { showToast } from "./utils.js";

export class RealtimeSocketClient {
  constructor(apiBaseUrl, getToken) {
    this.apiBaseUrl = apiBaseUrl;
    this.getToken = getToken;
    this.ws = null;
    this.listeners = new Map();
    this.reconnectAttempts = 0;
    this.shouldReconnect = false;
  }

  on(eventName, handler) {
    if (!this.listeners.has(eventName)) {
      this.listeners.set(eventName, []);
    }
    this.listeners.get(eventName).push(handler);
  }

  emitLocal(eventName, payload) {
    const handlers = this.listeners.get(eventName) || [];
    handlers.forEach((fn) => fn(payload));
  }

  connect() {
    const token = this.getToken();
    if (!token) return;
    this.shouldReconnect = true;

    const wsUrl = this.apiBaseUrl.replace(/^http/i, "ws") + `/socket.io/?EIO=4&transport=websocket&token=${encodeURIComponent(token)}`;
    try {
      this.ws = new WebSocket(wsUrl);
      this.ws.onopen = () => {
        this.reconnectAttempts = 0;
        this.emitLocal("status", "online");
      };
      this.ws.onmessage = (evt) => {
        if (typeof evt.data === "string" && evt.data.startsWith("42")) {
          try {
            const [evName, evPayload] = JSON.parse(evt.data.slice(2));
            this.emitLocal(evName, evPayload);
          } catch {}
        }
      };
      this.ws.onclose = () => {
        this.emitLocal("status", "offline");
        this.scheduleReconnect();
      };
      this.ws.onerror = () => {
        this.emitLocal("status", "reconnecting");
      };
    } catch {
      this.scheduleReconnect();
    }
  }

  scheduleReconnect() {
    if (!this.shouldReconnect) return;
    const delay = Math.min(30000, 1000 * Math.pow(2, this.reconnectAttempts++));
    setTimeout(() => this.connect(), delay);
  }

  disconnect() {
    this.shouldReconnect = false;
    if (this.ws) {
      this.ws.close();
      this.ws = null;
    }
  }

  sendEvent(eventName, payload) {
    if (this.ws && this.ws.readyState === WebSocket.OPEN) {
      this.ws.send("42" + JSON.stringify([eventName, payload]));
      return true;
    }
    return false;
  }
}

export function updateConnectionBadge(status) {
  const dot = document.querySelector(".conn-dot");
  const label = document.getElementById("connectionLabel");
  if (!dot || !label) return;
  if (status === "online") {
    dot.style.background = "var(--success)";
    label.textContent = "Terhubung";
  } else if (status === "reconnecting") {
    dot.style.background = "#F59E0B";
    label.textContent = "Menghubungkan...";
    showToast("Koneksi terganggu, mencoba menyambung ulang...");
  } else {
    dot.style.background = "var(--danger)";
    label.textContent = "Offline";
  }
}
