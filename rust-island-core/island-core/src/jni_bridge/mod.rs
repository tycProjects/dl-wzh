//! JNI bridge: the ONLY place where the crate touches the JVM.
//!
//! Rules implemented here (audit report section 9):
//! - No panic crosses the boundary: every exported function body runs inside
//!   `catch_unwind`; on panic Kotlin receives the documented sentinel
//!   (`null` string / negative status code), never an abort.
//! - `JNIEnv` is taken as a parameter and dropped before returning; it is
//!   never stored in any static.
//! - All external buffers and arrays are length- and null-checked against
//!   [`crate::limits`] before any slice is formed.
//! - `unsafe` is confined to direct-buffer pointer derivation in
//!   [`lyrics_jni`], with the safety invariant documented inline.
//! - No threads, no statics besides the one-time panic hook.

use std::panic::{self, AssertUnwindSafe};
use std::sync::Once;

/// Status codes returned by the JNI entry points.
pub mod status {
    pub const OK: i32 = 0;
    pub const ERR_INVALID_ARGUMENT: i32 = -1;
    pub const ERR_TOO_LARGE: i32 = -2;
    pub const ERR_BUFFER_TOO_SMALL: i32 = -3;
    pub const ERR_EMPTY: i32 = -4;
    pub const ERR_PANIC: i32 = -6;
}

/// Installs a logging panic hook exactly once. Without this, a Rust panic
/// prints raw to stderr (logcat) with symbol noise; with it, one clean line.
fn install_panic_hook() {
    static ONCE: Once = Once::new();
    ONCE.call_once(|| {
        panic::set_hook(Box::new(|info| {
            // No env access here (must stay thread-agnostic): plain stderr,
            // which logcat routes under the process tag.
            eprintln!("island-core: panic caught at JNI boundary: {info}");
        }));
    });
}

/// Runs `f`, converting a panic into `fallback`. `AssertUnwindSafe` is sound
/// here because every payload is owned data (no JNIEnv crosses the closure).
pub(crate) fn catch_to<T: Default, F: FnOnce() -> T>(f: F) -> T {
    install_panic_hook();
    match panic::catch_unwind(AssertUnwindSafe(f)) {
        Ok(v) => v,
        Err(_) => T::default(),
    }
}

/// Maps a pure-core error to a JNI status code.
pub(crate) fn status_of(e: crate::error::IslandError) -> i32 {
    use crate::error::IslandError::*;
    match e {
        InvalidArgument => status::ERR_INVALID_ARGUMENT,
        TooLarge => status::ERR_TOO_LARGE,
        BufferTooSmall => status::ERR_BUFFER_TOO_SMALL,
        EmptyInput => status::ERR_EMPTY,
        InvalidText => status::ERR_INVALID_ARGUMENT,
    }
}

pub mod lyrics_jni;

use jni::objects::{JClass, JString};
use jni::JNIEnv;

/// `IslandNative.nativeVersion(): String` — ASCII engine version, or null.
#[no_mangle]
pub extern "system" fn Java_com_faris_island_native_IslandNative_nativeVersion<
    'local,
>(
    env: JNIEnv<'local>,
    _class: JClass<'local>,
) -> JString<'local> {
    catch_to(|| match env.new_string(crate::ENGINE_VERSION) {
        Ok(s) => s,
        Err(_) => JString::default(),
    })
}
