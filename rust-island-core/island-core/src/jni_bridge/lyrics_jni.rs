//! Lyrics parsing entry point.
//!
//! Data crosses as plain UTF-8 byte arrays (`String.toByteArray(UTF_8)` on
//! the Kotlin side) instead of `java.lang.String`: this avoids the
//! modified-UTF-8 representation JNI uses for `String` (supplementary
//! characters such as emoji in song lyrics would not round-trip) and keeps
//! the transfer bounded by [`crate::limits::MAX_TEXT_BYTES`].
//!
//! STAGE 175: the exported symbols were fixed — they must be
//! `Java_<fully.qualified.kotlin.Class>_<method>` with dots replaced by
//! underscores. The Kotlin class is `com.faris.island.native.LyricsParser`,
//! so the symbols are `Java_com_faris_island_native_LyricsParser_*`
//! (the previous `LyricsParserNative_*` names never resolved and the native
//! path silently fell back on every call).
//!
//! Wire formats (UTF-8):
//! - `parseLrcNative`  : one line per cue, `timeMs<TAB>text\n`.
//! - `parseQrcNative`  : one line per cue, `start<TAB>end<TAB>text<TAB>words`
//!   (see `lyrics::word::encode_cue_wire`).
//! - `parseTtmlNative` : same cue wire as QRC.
//! Kotlin maps the cues to its `LyricCue` model; a null result means
//! "unavailable/errored" and the caller uses its Kotlin fallback.

use super::catch_to;
use crate::lyrics::{encode_cue_wire, parse_lrc, parse_qrc, parse_ttml, strip_ttml};
use jni::objects::{JByteArray, JClass};
use jni::JNIEnv;

/// `LyricsParser.parseLrcNative(byte[] utf8): byte[]`
///
/// Returns null when the input is empty/too large or the parser panicked —
/// Kotlin then uses its fallback implementation ([LyricsRepository.parse]).
#[no_mangle]
pub extern "system" fn Java_com_faris_island_native_LyricsParser_parseLrcNative<
    'local,
>(
    mut env: JNIEnv<'local>,
    _class: JClass<'local>,
    utf8: JByteArray<'local>,
) -> JByteArray<'local> {
    catch_to(|| parse_lrc_entry(&mut env, &utf8).unwrap_or_default())
}

/// `LyricsParser.stripTtmlNative(byte[] utf8): byte[]` — tag-free plain
/// text, null on invalid input.
#[no_mangle]
pub extern "system" fn Java_com_faris_island_native_LyricsParser_stripTtmlNative<
    'local,
>(
    mut env: JNIEnv<'local>,
    _class: JClass<'local>,
    utf8: JByteArray<'local>,
) -> JByteArray<'local> {
    catch_to(|| strip_ttml_entry(&mut env, &utf8).unwrap_or_default())
}

/// `LyricsParser.parseQrcNative(byte[] utf8, long durationMs): byte[]`
///
/// Full QRC pipeline in native code: `LyricContent="..."` extraction,
/// `decodeXml`, header/word scan, credit filtering. Null on
/// unavailable/invalid/panic — Kotlin rebuilds the cues with its own parser.
#[no_mangle]
pub extern "system" fn Java_com_faris_island_native_LyricsParser_parseQrcNative<
    'local,
>(
    mut env: JNIEnv<'local>,
    _class: JClass<'local>,
    utf8: JByteArray<'local>,
    duration_ms: i64,
) -> JByteArray<'local> {
    catch_to(|| {
        cue_entry(&mut env, &utf8, |text| {
            parse_qrc(text, duration_ms).map(|cues| encode_cue_wire(&cues))
        })
        .unwrap_or_default()
    })
}

/// `LyricsParser.parseTtmlNative(byte[] utf8, int maxLines): byte[]`
#[no_mangle]
pub extern "system" fn Java_com_faris_island_native_LyricsParser_parseTtmlNative<
    'local,
>(
    mut env: JNIEnv<'local>,
    _class: JClass<'local>,
    utf8: JByteArray<'local>,
    max_lines: i32,
) -> JByteArray<'local> {
    catch_to(|| {
        cue_entry(&mut env, &utf8, |text| {
            let max = if max_lines < 0 { 0 } else { max_lines as usize };
            parse_ttml(text, max).map(|cues| encode_cue_wire(&cues))
        })
        .unwrap_or_default()
    })
}

fn read_text(env: &mut JNIEnv<'_>, utf8: &JByteArray<'_>) -> Option<String> {
    if utf8.is_null() {
        return None;
    }
    let len = env.get_array_length(utf8).unwrap_or(0) as usize;
    if len == 0 || len > crate::limits::MAX_TEXT_BYTES {
        return None;
    }
    let bytes = env.convert_byte_array(utf8).ok()?;
    String::from_utf8(bytes).ok()
}

fn bytes_out<'a>(env: &mut JNIEnv<'a>, data: &[u8]) -> Option<JByteArray<'a>> {
    env.byte_array_from_slice(data).ok()
}

fn parse_lrc_entry<'a>(env: &mut JNIEnv<'a>, utf8: &JByteArray<'_>) -> Option<JByteArray<'a>> {
    let text = read_text(env, utf8)?;
    let lines = match parse_lrc(&text) {
        Ok(v) => v,
        Err(_) => return None,
    };
    if lines.is_empty() {
        // An empty, valid result is still a result: return a zero-length array
        // so Kotlin can tell "parsed, no cues" (fallback) from "error" (null).
        return bytes_out(env, &[]);
    }
    let mut out = String::with_capacity(16 * lines.len());
    for l in lines {
        out.push_str(&l.time_ms.to_string());
        out.push('\t');
        out.push_str(&l.text);
        out.push('\n');
    }
    bytes_out(env, out.as_bytes())
}

fn strip_ttml_entry<'a>(
    env: &mut JNIEnv<'a>,
    utf8: &JByteArray<'_>,
) -> Option<JByteArray<'a>> {
    let text = read_text(env, utf8)?;
    let stripped = match strip_ttml(&text) {
        Ok(v) => v,
        Err(_) => return None,
    };
    bytes_out(env, stripped.as_bytes())
}

/// Shared entry for the cue-wire parsers: `Ok("")` (parsed, zero cues) is a
/// valid result; `Err` or a null input becomes None (Kotlin fallback).
fn cue_entry<'a, F>(env: &mut JNIEnv<'a>, utf8: &JByteArray<'_>, f: F) -> Option<JByteArray<'a>>
where
    F: FnOnce(&str) -> crate::error::IslandResult<String>,
{
    let text = read_text(env, utf8)?;
    match f(&text) {
        Ok(wire) => bytes_out(env, wire.as_bytes()),
        Err(_) => None,
    }
}
