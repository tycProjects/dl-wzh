// TypeScript, Frida + frida-il2cpp-bridge, Android (Unity IL2CPP) - class/method recon by keyword
import "frida-il2cpp-bridge";

const KEYWORDS = ["player", "health", "weapon", "camera", "damage", "ammo"];

Il2Cpp.perform(() => {
  for (const asm of Il2Cpp.domain.assemblies) {
    for (const klass of asm.image.classes) {
      const cname = klass.name.toLowerCase();
      if (!KEYWORDS.some((k) => cname.includes(k))) continue;
      console.log(`[class] ${asm.name} :: ${klass.namespace}.${klass.name}`);
      for (const f of klass.fields) {
        console.log(`  field  ${f.type.name} ${f.name} @ 0x${f.offset.toString(16)}`);
      }
      for (const m of klass.methods) {
        console.log(`  method ${m.returnType.name} ${m.name} (${m.parameters.length} args) rva=${m.relativeVirtualAddress}`);
      }
    }
  }
});
