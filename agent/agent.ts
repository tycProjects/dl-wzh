// TypeScript, Frida + frida-il2cpp-bridge, Android (Unity IL2CPP) - menu state client
import "frida-il2cpp-bridge";
import { BUILD, HANDLERS } from "./build_config";

const MENU_HOST = "127.0.0.1";
const MENU_PORT = 37100; // must match OverlayService.PORT

let build_ok = false;
const last_applied: Record<string, boolean> = {};

function log(msg: string): void {
  console.log(`[ffmenu] ${msg}`);
}

function check_build(): void {
  const m = Process.findModuleByName("libil2cpp.so");
  if (m === null) {
    log("libil2cpp.so not found, handlers stay blocked");
    return;
  }
  log(`libil2cpp.so base=${m.base} size=${m.size}`);
  if (BUILD.libil2cpp_size === null) {
    log("BUILD.libil2cpp_size is unset: record the size above in build_config.ts, handlers stay blocked");
    return;
  }
  if (BUILD.libil2cpp_size !== m.size) {
    log(`size mismatch (expected ${BUILD.libil2cpp_size}), different build, handlers stay blocked`);
    return;
  }
  build_ok = true;
  log("build identity matches BUILD config");
}

function apply_state(state: Record<string, boolean>): void {
  for (const id of Object.keys(state)) {
    const on = state[id] === true;
    if (last_applied[id] === on) continue;
    last_applied[id] = on;
    const handler = HANDLERS[id];
    if (handler === undefined) {
      log(`${id} -> ${on}: unbound (no handler)`);
      continue;
    }
    if (!build_ok) {
      log(`${id} -> ${on}: blocked (build not verified)`);
      continue;
    }
    try {
      Il2Cpp.perform(() => handler(on));
      log(`${id} -> ${on}: applied`);
    } catch (e) {
      log(`${id} -> ${on}: handler threw: ${e}`);
    }
  }
}

function handle_line(line: string): void {
  if (line.length === 0) return;
  try {
    apply_state(JSON.parse(line) as Record<string, boolean>);
  } catch (e) {
    log(`bad state line: ${e}`);
  }
}

function ascii(buf: ArrayBuffer): string {
  return String.fromCharCode.apply(null, Array.from(new Uint8Array(buf)));
}

async function pump(): Promise<void> {
  for (;;) {
    try {
      const conn = await Socket.connect({ host: MENU_HOST, port: MENU_PORT });
      log("connected to menu");
      let buf = "";
      for (;;) {
        const chunk = await conn.input.read(4096);
        if (chunk.byteLength === 0) break;
        buf += ascii(chunk);
        let nl = buf.indexOf("\n");
        while (nl >= 0) {
          handle_line(buf.slice(0, nl));
          buf = buf.slice(nl + 1);
          nl = buf.indexOf("\n");
        }
      }
      log("menu closed the connection");
    } catch (_e) {
      // menu app not running or connection refused: retry
    }
    await new Promise<void>((resolve) => setTimeout(resolve, 2000));
  }
}

Il2Cpp.perform(() => {
  check_build();
});
pump();
