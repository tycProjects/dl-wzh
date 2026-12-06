const FIREBASE_CONFIG = {
  apiKey: "REPLACE_WITH_YOUR_FIREBASE_WEB_API_KEY",
  authDomain: "proxy-b73b2.firebaseapp.com",
  databaseURL: "https://proxy-b73b2-default-rtdb.firebaseio.com",
  projectId: "proxy-b73b2",
  storageBucket: "proxy-b73b2.appspot.com",
  messagingSenderId: "100000000000",
  appId: "1:100000000000:web:ultrammo200"
};

const MODULES_META = [
  { id: "dashboard", name: "Dashboard", file: "dashboard.html", icon: "📊" },
  { id: "mmo", name: "MMO & Kiếm tiền", file: "mmo.html", icon: "💰" },
  { id: "affiliate", name: "Affiliate", file: "affiliate.html", icon: "🔗" },
  { id: "products", name: "Cửa hàng", file: "products.html", icon: "🏪" },
  { id: "orders", name: "Đơn hàng", file: "orders.html", icon: "📦" },
  { id: "crm", name: "CRM Khách hàng", file: "crm.html", icon: "👥" },
  { id: "finance", name: "Tài chính", file: "finance.html", icon: "💳" },
  { id: "ai", name: "AI Studio", file: "ai.html", icon: "🤖" },
  { id: "marketing", name: "Marketing", file: "marketing.html", icon: "📣" },
  { id: "seo", name: "SEO", file: "seo.html", icon: "🔍" },
  { id: "projects", name: "Quản lý dự án", file: "projects.html", icon: "📁" },
  { id: "tasks", name: "Quản lý công việc", file: "tasks.html", icon: "✅" },
  { id: "notes", name: "Ghi chú & Tài liệu", file: "notes.html", icon: "📝" },
  { id: "team", name: "Đội nhóm", file: "team.html", icon: "🤝" },
  { id: "notifications", name: "Thông báo", file: "notifications.html", icon: "🔔" },
  { id: "tools", name: "Công cụ tiện ích", file: "tools.html", icon: "🛠️" },
  { id: "files", name: "File Manager", file: "files.html", icon: "🗂️" },
  { id: "account", name: "Hồ sơ & Tài khoản", file: "account.html", icon: "👤" },
  { id: "admin", name: "Quản trị Admin", file: "admin.html", icon: "🛡️" },
  { id: "settings", name: "Hệ thống", file: "settings.html", icon: "⚙️" }
];

const Store = {
  prefix: "ultrammo_v2_",
  get(key, fallback = []) {
    try { const raw = localStorage.getItem(this.prefix + key); return raw ? JSON.parse(raw) : fallback; }
    catch (e) { return fallback; }
  },
  set(key, val) {
    localStorage.setItem(this.prefix + key, JSON.stringify(val));
    this.logActivity("Cập nhật: " + key);
  },
  logActivity(msg) {
    const logs = this.get("logs", []);
    logs.unshift({ id: Date.now(), time: new Date().toLocaleString("vi-VN"), msg });
    localStorage.setItem(this.prefix + "logs", JSON.stringify(logs.slice(0, 100)));
  },
  exportAll() {
    const dump = {};
    for (let i = 0; i < localStorage.length; i++) {
      const k = localStorage.key(i);
      if (k && k.startsWith(this.prefix)) dump[k] = JSON.parse(localStorage.getItem(k));
    }
    return JSON.stringify(dump, null, 2);
  },
  importAll(jsonStr) {
    const data = JSON.parse(jsonStr);
    Object.keys(data).forEach(k => { if (k.startsWith(this.prefix)) localStorage.setItem(k, JSON.stringify(data[k])); });
    this.logActivity("Khôi phục sao lưu thành công");
  },
  resetAll() {
    Object.keys(localStorage).filter(k => k.startsWith(this.prefix)).forEach(k => localStorage.removeItem(k));
  }
};

function seedInitialData() {
  if (!localStorage.getItem(Store.prefix + "seeded")) {
    Store.set("mmo_tasks", [
      { id: 1, title: "Khảo sát người dùng App tài chính", type: "Survey", reward: 45000, status: "Hoàn thành", platform: "TimeBucks" },
      { id: 2, title: "Offer đăng ký ví điện tử", type: "Offer CPA", reward: 120000, status: "Đang làm", platform: "Accesstrade" }
    ]);
    Store.set("aff_links", [
      { id: 1, name: "Khóa học MMO Automation", url: "https://example.com/ref?u=ultra", slug: "mmo-auto", clicks: 342, conv: 19, commission: 1900000, partner: "Accesstrade" }
    ]);
    Store.set("products", [
      { id: 1, sku: "PRD-01", name: "Tài khoản Canva Pro 1 Năm", category: "Phần mềm", price: 150000, cost: 40000, stock: 50 },
      { id: 2, sku: "PRD-02", name: "Ebook Affiliate 2026", category: "Tài liệu số", price: 99000, cost: 0, stock: 999 }
    ]);
    Store.set("orders", [
      { id: "ORD-1001", customer: "Nguyễn Văn An", product: "Tài khoản Canva Pro 1 Năm", qty: 1, total: 150000, status: "Đã giao", date: "2026-12-05" }
    ]);
    Store.set("customers", [
      { id: 1, name: "Nguyễn Văn An", phone: "0901234567", email: "an.nv@gmail.com", tier: "VIP", spent: 1500000, note: "Khách VIP" }
    ]);
    Store.set("finance", [
      { id: 1, type: "Thu", category: "Affiliate", amount: 2620000, wallet: "Ví Momo", date: "2026-12-04", note: "Rút hoa hồng" },
      { id: 2, type: "Chi", category: "Quảng cáo", amount: 500000, wallet: "Thẻ Visa", date: "2026-12-05", note: "Chạy Ads" }
    ]);
    Store.set("projects", [{ id: 1, name: "Web vệ tinh SEO", client: "Nội bộ", deadline: "2026-12-25", progress: 65, status: "Đang chạy" }]);
    Store.set("tasks", [{ id: 1, title: "Viết 5 bài chuẩn SEO", priority: "Cao", due: "2026-12-08", done: false }]);
    Store.set("notes", [{ id: 1, title: "Kịch bản chốt sale", tag: "Sales", content: "Chào hỏi -> Tư vấn -> Chốt đơn", updated: "2026-12-06" }]);
    Store.set("team", [{ id: 1, name: "Sùng Tuấn Anh", email: "admin@ultrammo.app", role: "Admin", status: "Hoạt động" }]);
    Store.set("campaigns", [{ id: 1, name: "Flash Sale Cuối Năm", channel: "Facebook", budget: 2000000, leads: 85, status: "Đang chạy" }]);
    Store.set("seo_keywords", [{ id: 1, keyword: "kiếm tiền online tại nhà", volume: 18100, difficulty: "Trung bình", rank: 8 }]);
    Store.set("files", [{ id: 1, name: "bang-gia-2026.txt", size: "2 KB", type: "Tài liệu", date: "2026-12-01", content: "Bảng giá dịch vụ ULTRA MMO 2.0" }]);
    localStorage.setItem(Store.prefix + "seeded", "1");
  }
}

function showToast(msg, type = "info") {
  let box = document.getElementById("toast-box");
  if (!box) { box = document.createElement("div"); box.id = "toast-box"; document.body.appendChild(box); }
  const el = document.createElement("div");
  el.className = "toast " + type;
  el.textContent = msg;
  box.appendChild(el);
  setTimeout(() => el.remove(), 3500);
}

function initTheme() {
  document.documentElement.setAttribute("data-theme", localStorage.getItem(Store.prefix + "theme") || "dark");
}
function toggleTheme() {
  const next = (document.documentElement.getAttribute("data-theme") || "dark") === "dark" ? "light" : "dark";
  document.documentElement.setAttribute("data-theme", next);
  localStorage.setItem(Store.prefix + "theme", next);
  showToast("Đã đổi sang chế độ " + (next === "dark" ? "Tối" : "Sáng"), "success");
}
function fmtVND(num) { return Number(num || 0).toLocaleString("vi-VN") + " đ"; }
function confirmDelete(label, cb) {
  if (window.confirm('Xác nhận xóa "' + label + '"?')) { cb(); showToast("Đã xóa: " + label, "success"); }
}
function downloadFile(filename, content, mime = "text/plain;charset=utf-8") {
  const a = document.createElement("a");
  a.href = URL.createObjectURL(new Blob([content], { type: mime }));
  a.download = filename;
  a.click();
}

const AuthManager = {
  getUser() { return Store.get("user", null); },
  setUser(u) { Store.set("user", u); },
  logout() {
    if (window.AndroidNative && window.AndroidNative.signOut) window.AndroidNative.signOut();
    localStorage.removeItem(Store.prefix + "user");
    showToast("Đã đăng xuất", "info");
    setTimeout(() => { location.href = "login.html"; }, 500);
  },
  isFirebaseConfigured() { return FIREBASE_CONFIG.apiKey && !FIREBASE_CONFIG.apiKey.startsWith("REPLACE_"); },
  async syncToCloud() {
    const user = this.getUser();
    if (!user) return showToast("Cần đăng nhập trước", "error");
    if (!this.isFirebaseConfigured()) return showToast("Chưa cấu hình FIREBASE_CONFIG.apiKey trong js/core.js", "error");
    try {
      const res = await fetch(FIREBASE_CONFIG.databaseURL + "/users/" + user.uid + "/backup.json", {
        method: "PUT", headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ updatedAt: Date.now(), data: JSON.parse(Store.exportAll()) })
      });
      if (!res.ok) throw new Error("HTTP " + res.status);
      showToast("Đồng bộ Firebase thành công!", "success");
    } catch (e) { showToast("Lỗi Firebase: " + e.message, "error"); }
  }
};

window.onAndroidGoogleAuth = function(res) {
  if (res.success && res.user) {
    AuthManager.setUser({ ...res.user, provider: "google-android" });
    showToast(res.message, "success");
    setTimeout(() => { location.href = "dashboard.html"; }, 600);
  } else { showToast(res.message || "Lỗi đăng nhập Google", "error"); }
};

function renderShell(activeId, pageTitle) {
  initTheme();
  seedInitialData();
  const user = AuthManager.getUser();
  const disabledMods = Store.get("disabled_modules", []);
  const sidebarItems = MODULES_META.filter(m => !disabledMods.includes(m.id)).map(m =>
    `<a href="${m.file}" class="nav-item ${m.id === activeId ? "active" : ""}"><span>${m.icon}</span><span>${m.name}</span></a>`
  ).join("");

  const shell = document.getElementById("app-shell");
  if (!shell) return;
  const inner = shell.innerHTML;
  shell.outerHTML = `
    <header class="topbar">
      <a href="dashboard.html" class="brand"><span>⚡ ULTRA MMO</span><span class="brand-badge">2.0</span></a>
      <div class="top-actions">
        <a href="modules.html" class="btn btn-outline btn-sm">20 Modules</a>
        <button onclick="toggleTheme()" class="btn btn-outline btn-sm">🌓</button>
        <a href="account.html" class="btn btn-primary btn-sm">${user ? user.name : "Đăng nhập"}</a>
      </div>
    </header>
    <div class="app-container">
      <aside class="sidebar">
        <a href="modules.html" class="nav-item ${activeId === "modules" ? "active" : ""}"><span>🧩</span><span>20 Module (210 tính năng)</span></a>
        <hr style="border:0;border-top:1px solid var(--border);margin:6px 0;">
        ${sidebarItems}
      </aside>
      <main class="main-content">
        <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px;margin-bottom:14px;">
          <h1 style="font-size:1.25rem;">${pageTitle}</h1>
          <div style="display:flex;gap:6px;flex-wrap:wrap;">
            <span class="badge badge-local">LOCAL: Hoạt động</span>
            <span class="badge badge-firebase">FIREBASE: ${AuthManager.isFirebaseConfigured() ? "Đã cấu hình" : "Chờ API Key"}</span>
          </div>
        </div>
        ${inner}
      </main>
    </div>
    <nav class="bottom-nav">
      <a href="dashboard.html" class="bnav-item ${activeId === "dashboard" ? "active" : ""}"><span>📊</span>Tổng quan</a>
      <a href="mmo.html" class="bnav-item ${activeId === "mmo" ? "active" : ""}"><span>💰</span>MMO</a>
      <a href="modules.html" class="bnav-item ${activeId === "modules" ? "active" : ""}"><span>🧩</span>20 Module</a>
      <a href="finance.html" class="bnav-item ${activeId === "finance" ? "active" : ""}"><span>💳</span>Tài chính</a>
      <a href="account.html" class="bnav-item ${activeId === "account" ? "active" : ""}"><span>👤</span>Cá nhân</a>
    </nav>
  `;
}
