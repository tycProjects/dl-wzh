// TypeScript, Frida + frida-il2cpp-bridge, Android - every build-dependent value lives here.
// null means UNSET (not zero). Fill from your own dump of the exact build you run.

export interface BuildInfo {
  package_name: string | null;     // from `pm list packages | grep freefire`
  libil2cpp_size: number | null;   // Module.size printed by the agent on first run (runtime, bytes)
  metadata_version: number | null; // header of global-metadata.dat
  source: string | null;           // where these values were measured (build/version string)
}

export const BUILD: BuildInfo = {
  package_name: null,
  libil2cpp_size: null,
  metadata_version: null,
  source: null,
};

// feature id (from app/src/main/assets/features.json) -> function applying the toggle.
// Empty on purpose: every handler needs class/method names from your recon dump.
export type Handler = (on: boolean) => void;
export const HANDLERS: Record<string, Handler> = {};
