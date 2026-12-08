# Third-party notices

The native tunnel engine and submodules below are vendored under `app/src/main/jni/hev-socks5-tunnel/`. Their upstream license files are retained in place. The project-owned UI, parser and service code does not replace those notices.

| Component | Upstream | License | Included notice |
|---|---|---|---|
| hev-socks5-tunnel | [heiher/hev-socks5-tunnel](https://github.com/heiher/hev-socks5-tunnel), source snapshot commit `0bdd856` | MIT | `app/src/main/jni/hev-socks5-tunnel/LICENSE` |
| hev-socks5-core | [heiher/hev-socks5-core](https://github.com/heiher/hev-socks5-core), tunnel-engine submodule | MIT | `app/src/main/jni/hev-socks5-tunnel/src/core/LICENSE` |
| hev-task-system | [heiher/hev-task-system](https://github.com/heiher/hev-task-system) | MIT | `app/src/main/jni/hev-socks5-tunnel/third-part/hev-task-system/LICENSE` |
| lwIP | [lwip-tcpip/lwip](https://github.com/lwip-tcpip/lwip) | BSD-style | `app/src/main/jni/hev-socks5-tunnel/third-part/lwip/LICENSE` |
| Wintun API header/license (Windows-only upstream material) | [WireGuard/Wintun](https://www.wintun.net/) | Header API/source and separate prebuilt-binary terms | `app/src/main/jni/hev-socks5-tunnel/third-part/wintun/LICENSE.txt` |
| yaml | [heiher/yaml](https://github.com/heiher/yaml) | MIT | `app/src/main/jni/hev-socks5-tunnel/third-part/yaml/LICENSE` |

The vendored tunnel engine is configured as an embedded native library and uses the upstream `hev_socks5_tunnel_main_from_str` and stats API. The project integration adds readiness and stop-request helpers in `hev-main.c`/`hev-main.h`; the JNI bridge in `src/hev-jni.c` uses those helpers to coordinate tunnel startup and shutdown. Preserve all upstream LICENSE files when copying, modifying or redistributing the source or APK.

Build-time/runtime dependencies declared in Gradle include AndroidX Core, AndroidX Activity and Kotlin Coroutines, distributed under Apache License 2.0. JUnit 4.13.2 is test-only. The included Gradle Wrapper scripts/JAR are Gradle tooling under the Gradle project's Apache License 2.0; they are not packaged into the APK. Wintun is not referenced by the Android `Android.mk` and no Wintun binary is included in this project or APK.
