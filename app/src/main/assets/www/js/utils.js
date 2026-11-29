export function formatTime24h(dateInput = new Date()) {
  const d = new Date(dateInput);
  return new Intl.DateTimeFormat("id-ID", {
    timeZone: "Asia/Jakarta",
    hour: "2-digit",
    minute: "2-digit",
    hour12: false
  }).format(d);
}

export function formatClockWithSeconds(dateInput = new Date()) {
  const d = new Date(dateInput);
  return new Intl.DateTimeFormat("id-ID", {
    timeZone: "Asia/Jakarta",
    hour: "2-digit",
    minute: "2-digit",
    second: "2-digit",
    hour12: false
  }).format(d);
}

export function formatFullDateWIB(dateInput = new Date()) {
  const d = new Date(dateInput);
  return new Intl.DateTimeFormat("id-ID", {
    timeZone: "Asia/Jakarta",
    weekday: "long",
    day: "numeric",
    month: "long",
    year: "numeric"
  }).format(d);
}

export function showToast(message) {
  const stack = document.getElementById("vexoraToastStack");
  if (!stack) return;
  const el = document.createElement("div");
  el.className = "toast-banner";
  el.textContent = message;
  stack.appendChild(el);
  setTimeout(() => el.remove(), 2800);
}
