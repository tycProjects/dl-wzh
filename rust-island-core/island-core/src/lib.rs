//! island-core — Android Island Rust Native Engine.
//!
//! Computational backend only. Android framework, Compose rendering,
//! accessibility service lifecycle and animation scheduling stay in Kotlin.
//! The Rust side is a set of pure, bounded, event-driven functions:
//!
//! - `lyrics`  : LRC/TTML/QRC text parsing + candidate scoring (Phase-4 target;
//!               strongest data-driven candidate from the 1.17.17 audit: up to
//!               2 MB text per song, regex compiled per line in the Kotlin path).
//!
//! Hard rules (see the audit report, sections 7 and 9):
//! - No threads are spawned. No timers. No polling. No global caches.
//!   Rust only runs when Kotlin calls it.
//! - No panic crosses the JNI boundary: every entry point is wrapped in
//!   [`catch_unwind`] and maps failure to a sentinel Kotlin understands.
//! - All external input is validated (null pointers, buffer bounds, caps).
//! - `JNIEnv` is never stored across calls or threads.
//! - Every feature has a Kotlin fallback in
//!   `com.faris.island.native.*`; the native path is an optimisation,
//!   never a requirement.

pub mod error;
pub mod lyrics;

pub mod jni_bridge;

/// Engine version reported to Kotlin through `IslandNative.version()`.
pub const ENGINE_VERSION: &str = concat!("island-core ", env!("CARGO_PKG_VERSION"));

/// Upper bounds applied to every entry point. Kotlin must enforce the same
/// caps before copying data across the boundary (defence in depth).
pub mod limits {
    /// Maximum pixels analysed in one call (2 MP) — the backdrop is <= 320 px
    /// on its longest edge, so this is already far above the real workload.
    pub const MAX_PIXELS: usize = 2_000_000;
    /// Maximum RGBA byte length accepted for one buffer (8 MiB).
    pub const MAX_PIXEL_BUFFER_BYTES: usize = MAX_PIXELS * 4;
    /// Maximum lyrics/source text accepted by the parser (matches the
    /// network body cap of 2 MB already enforced in LyricsRepository).
    pub const MAX_TEXT_BYTES: usize = 2_000_000;
    /// Maximum lines produced by a parser (protects against pathological input).
    pub const MAX_LINES: usize = 6_000;
    /// Maximum encoded parser output crossing JNI (defence against repeated-tag expansion).
    pub const MAX_WIRE_BYTES: usize = 8_000_000;
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn version_string_is_stable() {
        assert!(ENGINE_VERSION.starts_with("island-core "));
    }
}
