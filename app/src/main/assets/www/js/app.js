import { formatClockWithSeconds, showToast } from "./utils.js";
import { getSession, clearSession, requestOtp, confirmOtp } from "./auth.js";
import { loadSettings, saveSettings, renderSettingsPanel } from "./settings.js";
import { RealtimeSocketClient, updateConnectionBadge } from "./socket.js";
import { fetchConversations, renderConversations, sendRealtimeMessage, flushOutboxQueue } from "./chat.js";
import { fetchMessages, renderMessages } from "./messages.js";
import { WebRtcCallController } from "./webrtc.js";

const API_BASE_URL = "http://10.0.2.2:4000"; // Replace with production HTTPS domain

const state = {
  session: null,
  user: null,
  settings: null,
  conversations: [],
  activeConversationId: null,
  messages: [],
  onboardingStep: 0
};

const ONBOARDING_STEPS = [
  { title: "Selamat datang di VEXORA", desc: "Aplikasi pesan instan modern dengan tampilan Liquid Glass bening dan responsif." },
  { title: "Kirim pesan secara real-time", desc: "Sinkronisasi pesan instan dengan antrean otomatis saat koneksi terputus." },
  { title: "Berbagi foto dan video", desc: "Kirim gambar, video, dokumen, stiker, dan voice note dengan mudah." },
  { title: "Terhubung melalui panggilan", desc: "Panggilan suara dan video berbasis WebRTC yang adaptif." },
  { title: "Atur privasi sesuai keinginan", desc: "Kendalikan visibilitas profil, status 24 jam, blokir kontak, dan sesi perangkat." }
];

const socketClient = new RealtimeSocketClient(API_BASE_URL, () => state.session && state.session.accessToken);
const callController = new WebRtcCallController(socketClient, API_BASE_URL, () => state.session && state.session.accessToken);

function startClock() {
  const el = document.getElementById("liveClock24h");
  const tick = () => {
    if (el) el.textContent = formatClockWithSeconds(new Date());
  };
  tick();
  setInterval(tick, 1000);
}

function startAmbientParticles() {
  const canvas = document.getElementById("ambientParticlesCanvas");
  if (!canvas) return;
  if (window.matchMedia && window.matchMedia("(prefers-reduced-motion: reduce)").matches) return;
  const ctx = canvas.getContext("2d");
  const resize = () => {
    canvas.width = window.innerWidth;
    canvas.height = window.innerHeight;
  };
  resize();
  window.addEventListener("resize", resize);

  const dots = Array.from({ length: 18 }, () => ({
    x: Math.random() * canvas.width,
    y: Math.random() * canvas.height,
    r: 1.5 + Math.random() * 2.5,
    vy: 0.2 + Math.random() * 0.4
  }));

  function frame() {
    ctx.clearRect(0, 0, canvas.width, canvas.height);
    ctx.fillStyle = "rgba(131, 207, 255, 0.16)";
    for (const d of dots) {
      d.y -= d.vy;
      if (d.y < -10) d.y = canvas.height + 10;
      ctx.beginPath();
      ctx.arc(d.x, d.y, d.r, 0, Math.PI * 2);
      ctx.fill();
    }
    requestAnimationFrame(frame);
  }
  requestAnimationFrame(frame);
}

function showOnboarding() {
  document.getElementById("onboardingScreen").style.display = "flex";
  const step = ONBOARDING_STEPS[state.onboardingStep];
  document.getElementById("onboardingStepBadge").textContent = `Langkah ${state.onboardingStep + 1} / ${ONBOARDING_STEPS.length}`;
  document.getElementById("onboardingTitle").textContent = step.title;
  document.getElementById("onboardingDesc").textContent = step.desc;
}

function showAuth() {
  document.getElementById("onboardingScreen").style.display = "none";
  document.getElementById("authScreen").style.display = "flex";
}

async function enterMainApp() {
  document.getElementById("onboardingScreen").style.display = "none";
  document.getElementById("authScreen").style.display = "none";
  document.getElementById("mainAppShell").style.display = "block";

  state.user = state.session.user;
  socketClient.connect();
  await flushOutboxQueue(API_BASE_URL, state.session.accessToken);
  state.conversations = await fetchConversations(API_BASE_URL, state.session.accessToken);
  renderConversations(document.getElementById("conversationList"), state.conversations, openConversation);
  renderSettingsPanel(document.getElementById("profileAndSettingsContainer"), state, async (next) => {
    state.settings = next;
    await saveSettings(next);
  });
}

async function openConversation(convId) {
  state.activeConversationId = convId;
  document.getElementById("activeChatView").style.display = "flex";
  document.getElementById("chatRoomTitle").textContent = `Percakapan ${String(convId).slice(0, 6)}`;
  state.messages = await fetchMessages(API_BASE_URL, state.session.accessToken, convId);
  renderMessages(document.getElementById("messagesTimeline"), state.messages, state.user.id);
}

function bindUi() {
  document.querySelectorAll(".bnav-btn").forEach((btn) => {
    btn.addEventListener("click", () => {
      document.querySelectorAll(".bnav-btn").forEach((b) => b.classList.remove("is-active"));
      btn.classList.add("is-active");
      document.querySelectorAll(".tab-panel").forEach((p) => p.classList.remove("is-active"));
      document.getElementById(btn.dataset.tab).classList.add("is-active");
    });
  });

  document.getElementById("nextOnboardingBtn").addEventListener("click", () => {
    if (state.onboardingStep < ONBOARDING_STEPS.length - 1) {
      state.onboardingStep += 1;
      showOnboarding();
    } else {
      showAuth();
    }
  });
  document.getElementById("skipOnboardingBtn").addEventListener("click", showAuth);

  document.getElementById("sendOtpBtn").addEventListener("click", async () => {
    const cc = document.getElementById("countryCodeSelect").value;
    const phone = document.getElementById("phoneNumberInput").value;
    const errEl = document.getElementById("authErrorMsg");
    errEl.textContent = "";
    try {
      const info = await requestOtp(API_BASE_URL, cc, phone);
      document.getElementById("otpPhoneStep").style.display = "none";
      document.getElementById("otpVerifyStep").style.display = "block";
      document.getElementById("otpSentInfo").textContent = `OTP dikirim ke ${info.phoneE164}`;
    } catch (err) {
      errEl.textContent = err.message;
    }
  });

  document.getElementById("verifyOtpBtn").addEventListener("click", async () => {
    const cc = document.getElementById("countryCodeSelect").value;
    const phone = document.getElementById("phoneNumberInput").value;
    const code = document.getElementById("otpCodeInput").value;
    const errEl = document.getElementById("otpVerifyErrorMsg");
    errEl.textContent = "";
    try {
      state.session = await confirmOtp(API_BASE_URL, cc, phone, code);
      await enterMainApp();
    } catch (err) {
      errEl.textContent = err.message;
    }
  });

  document.getElementById("closeChatRoomBtn").addEventListener("click", () => {
    document.getElementById("activeChatView").style.display = "none";
    state.activeConversationId = null;
  });

  document.getElementById("messageComposerForm").addEventListener("submit", async (e) => {
    e.preventDefault();
    const input = document.getElementById("messageTextInput");
    const text = input.value.trim();
    if (!text || !state.activeConversationId) return;
    input.value = "";
    const result = await sendRealtimeMessage(API_BASE_URL, state.session.accessToken, {
      conversationId: state.activeConversationId,
      msgType: "text",
      content: text
    });
    state.messages.push(result.message);
    renderMessages(document.getElementById("messagesTimeline"), state.messages, state.user.id);
  });

  document.getElementById("endCallBtn").addEventListener("click", () => {
    callController.endCall();
    document.getElementById("callOverlay").style.display = "none";
  });

  document.addEventListener("click", async (e) => {
    if (e.target && e.target.id === "logoutSessionBtn") {
      await clearSession();
      socketClient.disconnect();
      location.reload();
    }
  });

  socketClient.on("status", updateConnectionBadge);
  socketClient.on("message:new", ({ message }) => {
    if (message.conversation_id === state.activeConversationId) {
      state.messages.push(message);
      renderMessages(document.getElementById("messagesTimeline"), state.messages, state.user.id);
    }
    showToast("Pesan baru diterima.");
  });
}

async function init() {
  startClock();
  startAmbientParticles();
  bindUi();

  const bar = document.getElementById("splashProgress");
  if (bar) bar.style.width = "50%";

  state.settings = await loadSettings();
  state.session = await getSession();

  if (bar) bar.style.width = "100%";
  const splash = document.getElementById("splashScreen");
  splash.classList.add("is-done");
  setTimeout(() => { splash.style.display = "none"; }, 360);

  if (state.session && state.session.accessToken) {
    await enterMainApp();
  } else {
    showOnboarding();
  }
}

init();
