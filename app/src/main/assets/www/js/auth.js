import { idbGet, idbSet } from "./storage.js";
import { showToast } from "./utils.js";

export async function getSession() {
  return idbGet("auth_session", null);
}

export async function saveSession(sessionData) {
  await idbSet("auth_session", sessionData);
}

export async function clearSession() {
  await idbSet("auth_session", null);
}

export async function requestOtp(apiBaseUrl, countryCode, phoneNumber) {
  const res = await fetch(`${apiBaseUrl}/api/auth/send-otp`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ countryCode, phoneNumber })
  });
  const data = await res.json();
  if (!res.ok || !data.success) {
    throw new Error(data.message || "Gagal mengirim OTP.");
  }
  return data.data;
}

export async function confirmOtp(apiBaseUrl, countryCode, phoneNumber, otpCode) {
  const deviceName = window.VexoraBridge && window.VexoraBridge.getDeviceInfo
    ? window.VexoraBridge.getDeviceInfo()
    : "Android Device";
  const res = await fetch(`${apiBaseUrl}/api/auth/verify-otp`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ countryCode, phoneNumber, otpCode, deviceName })
  });
  const data = await res.json();
  if (!res.ok || !data.success) {
    throw new Error(data.message || "Verifikasi OTP gagal.");
  }
  await saveSession(data.data);
  showToast("Login nomor telepon berhasil.");
  return data.data;
}
