import { idbGet, idbSet } from "./storage.js";
import { showToast } from "./utils.js";

const DEFAULT_SETTINGS = {
  theme: "liquid_dark",
  accentColor: "#83CFFF",
  lastSeenPrivacy: "contacts",
  onlinePrivacy: "contacts",
  readReceipts: true,
  photoPrivacy: "everyone",
  aboutPrivacy: "everyone",
  statusPrivacy: "contacts",
  groupInvitePrivacy: "everyone",
  appLock: false,
  notificationPreview: true
};

export async function loadSettings() {
  const saved = await idbGet("user_settings", DEFAULT_SETTINGS);
  const merged = { ...DEFAULT_SETTINGS, ...(saved || {}) };
  applyTheme(merged.theme, merged.accentColor);
  return merged;
}

export function applyTheme(themeName, accentHex) {
  document.documentElement.setAttribute("data-theme", themeName || "liquid_dark");
  if (accentHex) {
    document.documentElement.style.setProperty("--accent-primary", accentHex);
  }
}

export async function saveSettings(nextSettings) {
  await idbSet("user_settings", nextSettings);
  applyTheme(nextSettings.theme, nextSettings.accentColor);
  showToast("Pengaturan tersimpan.");
}

export function renderSettingsPanel(container, state, onUpdate) {
  const u = state.user || {};
  container.innerHTML = `
    <div class="glass-card">
      <h3>Profil Pengguna</h3>
      <p class="text-muted">${u.display_name || "Pengguna VEXORA"} &bull; ${u.phone_e164 || ""}</p>
      <div class="field-group">
        <label>Nama Tampilan</label>
        <input type="text" id="profDisplayName" class="glass-input" value="${u.display_name || ""}" />
      </div>
      <div class="field-group">
        <label>Username Opsional</label>
        <input type="text" id="profUsername" class="glass-input" value="${u.username || ""}" />
      </div>
      <div class="field-group">
        <label>About</label>
        <input type="text" id="profAbout" class="glass-input" value="${u.about || ""}" />
      </div>
      <button type="button" class="glass-btn glass-btn--primary" id="saveProfileBtn">Simpan Profil</button>
    </div>

    <div class="glass-card mt-12">
      <h3>Tema &amp; Tampilan Liquid Glass</h3>
      <div class="field-group">
        <label>Tema</label>
        <select id="themeSelect" class="glass-input">
          <option value="liquid_dark" ${state.settings.theme === "liquid_dark" ? "selected" : ""}>Liquid Dark</option>
          <option value="liquid_light" ${state.settings.theme === "liquid_light" ? "selected" : ""}>Liquid Light</option>
          <option value="midnight_blue" ${state.settings.theme === "midnight_blue" ? "selected" : ""}>Midnight Blue</option>
          <option value="aurora_purple" ${state.settings.theme === "aurora_purple" ? "selected" : ""}>Aurora Purple</option>
        </select>
      </div>
      <div class="field-group">
        <label>Custom Accent Color</label>
        <input type="color" id="accentColorPicker" value="${state.settings.accentColor || "#83CFFF"}" />
      </div>
      <div class="row-gap">
        <button type="button" class="glass-btn glass-btn--sm" id="saveAppearanceBtn">Terapkan Tema</button>
        <button type="button" class="glass-btn glass-btn--sm glass-btn--danger" id="logoutSessionBtn">Logout</button>
      </div>
    </div>
  `;

  container.querySelector("#saveAppearanceBtn").addEventListener("click", () => {
    onUpdate({
      ...state.settings,
      theme: container.querySelector("#themeSelect").value,
      accentColor: container.querySelector("#accentColorPicker").value
    });
  });
}
