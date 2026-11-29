//! Word-timed lyrics parsing (QRC + TTML) — STAGE 175 migration of the two
//! heaviest remaining Kotlin CPU bursts (`LyricsRepository.qrcResult` and
//! `.ttmlResult`).
//!
//! Both providers deliver up to `MAX_RESPONSE_CHARS` (2 MB chars) of XML per
//! response and the Kotlin path sweeps it with per-span regex + `associate`
//! map allocations. The Rust port keeps the *exact* acceptance / rejection /
//! ordering semantics — same filter order, same arithmetic, same
//! truncation — so the native path can never change what the user sees.
//!
//! Faithfully ported (Kotlin reference in parentheses):
//! - QRC header `\[(\d+),(\d+)\]` must anchor at the start of the trimmed
//!   line; `toLongOrNull` overflow skips the line (i64 parse overflow → skip).
//! - Word tokens `\((\d+),(\d+)\)`: text between tokens is re-attached; a
//!   token whose number overflows is skipped WITHOUT advancing the cursor
//!   (Kotlin `?: continue`).
//! - `start > durationMs + 2000` (only when durationMs > 0) skips the line;
//!   the `+2000` wraps like Java on absurd inputs (`wrapping_add`).
//! - Final text = `joinWordSegments(word texts)` when words exist, else the
//!   raw rest; then `trim()`.
//! - Line filters in order: blank → starts with `[` → credit prefix
//!   `^(lyrics by|composed by|arranged by|producer)[:：]` (case-insensitive).
//!   The title/artist containment filter stays in KOTLIN (its
//!   `lowercase().filter { isLetterOrDigit }` must be bit-identical, and it
//!   runs on short strings anyway — zero cost).
//! - TTML: `<p ...>` paragraphs, attribute map where later duplicates win and
//!   the key is the part after the FIRST `:`; `begin ?: start` fallback;
//!   word `<span begin=... end=...>`; `endMs` stays optional everywhere.
//! - `parseTtmlTime`: `ms`/`s` suffixes, `H:M:S` / `M:S` colon forms, Java
//!   `Double.parseDouble` tolerance (trailing `f/F/d/D` accepted, `inf`
//!   rejected — Rust would otherwise accept what Java throws on), `NaN → 0`,
//!   saturation, `>= 0` only.
//! - `decodeXml`: sequential replaces in the exact Kotlin order
//!   (amp, lt, gt, quot, apos) followed by `&#NNN;` → truncated-to-16-bit
//!   char — sequential application means `&amp;lt;` decodes twice, exactly
//!   like the Kotlin chain.
//! - `joinWordSegments`: space inserted only between letter-or-digit
//!   neighbours and never inside CJK pairs (ranges 0x2E80..0x9FFF,
//!   0xF900..0xFAFF, 0x3040..0x30FF, 0xAC00..0xD7AF).
//!
//! Known, documented divergences (never observable in practice):
//! - whitespace/letter classification uses an exact port of Java
//!   `Character.isWhitespace` (Kotlin `isBlank`/`trim`) but non-ASCII
//!   letter-or-digit uses Rust's Alphabetic/Numeric properties, which
//!   over-include Nl/No/combining marks vs Java's `Character.isLetterOrDigit`.
//! - `Character.isWhitespace` inside `joinWordSegments` is redundant in the
//!   Kotlin source (letterOrDigit implies non-whitespace) and is skipped here.
//! - UTF-16 code-unit edge cases (a word segment starting with a lone
//!   surrogate) behave as non-letters on both sides.
//!
//! The wire format crossing JNI is UTF-8, one cue per line:
//! `startMs<TAB>endMs<TAB>text<TAB>words` with
//! `words = text<US>start[<US>end]` joined by `<RS>`. `\t`, `\n`, `\r`,
//! `\\`, US and RS inside text are backslash-escaped
//! (`\t` `\n` `\r` `\\` `\e` `\f`). An empty `endMs` field = null.

use crate::error::{IslandError, IslandResult};
use crate::limits;

/// One timed word inside a cue (Kotlin `media.LyricWord`).
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct WordTiming {
    pub text: String,
    pub start_ms: i64,
    pub end_ms: Option<i64>,
}

/// One timed line (Kotlin `media.LyricCue`).
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct WordCue {
    pub text: String,
    pub start_ms: i64,
    pub end_ms: Option<i64>,
    pub words: Vec<WordTiming>,
}

// ---------------------------------------------------------------------------
// Java character classification (exact ports)
// ---------------------------------------------------------------------------

/// Java `Character.isWhitespace` — Zs minus NBSP/figure/NB-hyphen spaces,
/// plus the ASCII control whitespace set.
pub(crate) fn is_java_ws(c: char) -> bool {
    matches!(c, '\t' | '\n' | '\u{000B}' | '\u{000C}' | '\r' | '\u{001C}'..='\u{001F}' | ' ')
        || matches!(
            c,
            '\u{1680}'
                | '\u{2000}'..='\u{2006}'
                | '\u{2008}'..='\u{200A}'
                | '\u{205F}'
                | '\u{3000}'
        )
}

/// Java `Character.isLetterOrDigit` for the ASCII range is exact; non-ASCII
/// uses Rust's Alphabetic/Numeric (documented over-inclusion).
pub(crate) fn is_letter_or_digit(c: char) -> bool {
    if c.is_ascii() {
        return c.is_ascii_alphanumeric();
    }
    c.is_alphabetic() || c.is_numeric()
}

/// Kotlin `String.isBlank()` (all chars Java-whitespace, or empty).
fn is_blank(s: &str) -> bool {
    s.chars().all(is_java_ws)
}

/// Kotlin `String.trim()` with Java whitespace semantics.
fn trim_java(s: &str) -> &str {
    s.trim_matches(is_java_ws)
}

// ---------------------------------------------------------------------------
// decodeXml — sequential replaces in the exact Kotlin order
// ---------------------------------------------------------------------------

/// Kotlin `decodeXml`:
/// ```kotlin
/// .replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
/// .replace("&quot;", "\"").replace("&apos;", "'")
/// .replace(numericEntity) { it.groupValues[1].toIntOrNull()?.toChar()?.toString() ?: it.value }
/// ```
/// Sequential application on the mutated string (so `&amp;lt;` → `&lt;` →
/// `<`, matching Kotlin), then one left-to-right scan for `&#digits;`.
pub(crate) fn decode_xml(s: &str) -> String {
    let out = s
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&apos;", "'");
    if !out.contains("&#") {
        return out;
    }
    let bytes = out.as_bytes();
    let mut result = String::with_capacity(out.len());
    let mut i = 0usize;
    while i < bytes.len() {
        if bytes[i] == b'&' {
            // &#(\d+); — digits then ';' (digits are ASCII by definition).
            if i + 1 < bytes.len() && bytes[i + 1] == b'#' {
                let d0 = i + 2;
                let mut d = d0;
                while d < bytes.len() && bytes[d].is_ascii_digit() {
                    d += 1;
                }
                if d > d0 && d < bytes.len() && bytes[d] == b';' {
                    let num_str = &out[d0..d];
                    // Kotlin: toIntOrNull() — 32-bit, overflow keeps the match verbatim.
                    match num_str.parse::<i32>() {
                        Ok(v) => {
                            // Kotlin Int.toChar() truncates to 16 bits (UTF-16 code unit).
                            let unit = (v as u32 & 0xFFFF) as u16;
                            if let Some(c) = char::from_u32(unit as u32) {
                                result.push(c);
                                i = d + 1;
                                continue;
                            }
                            // code unit 0xD800..0xDFFF is a lone surrogate: Rust String
                            // cannot hold it, Kotlin can. Substitute U+FFFD and note the
                            // (unobservable-in-practice) divergence in the report.
                            result.push('\u{FFFD}');
                            i = d + 1;
                            continue;
                        }
                        Err(_) => {
                            // Overflow: Kotlin keeps the whole match text verbatim.
                            result.push_str(&out[i..=d]);
                            i = d + 1;
                            continue;
                        }
                    }
                }
            }
        }
        // Copy one UTF-8 scalar.
        let start = i;
        i += 1;
        while i < bytes.len() && (bytes[i] & 0b1100_0000) == 0b1000_0000 {
            i += 1;
        }
        result.push_str(&out[start..i]);
    }
    result
}

// ---------------------------------------------------------------------------
// parseTtmlTime
// ---------------------------------------------------------------------------

/// Java `Double.parseDouble` subset: strips one trailing `f/F/d/D`, rejects
/// `inf` (Rust accepts it, Java throws), then parses.
fn java_double(s: &str) -> Option<f64> {
    let t = match s.as_bytes().last() {
        Some(b'f') | Some(b'F') | Some(b'd') | Some(b'D') => &s[..s.len() - 1],
        _ => s,
    };
    // Java rejects "inf" but accepts "infinity"/"nan" case-insensitively —
    // Rust accepts "inf" too, so reject it explicitly.
    if t.eq_ignore_ascii_case("inf") {
        return None;
    }
    t.parse::<f64>().ok()
}

/// Faithful port of `LyricsRepository.parseTtmlTime` (nullable Long).
pub(crate) fn parse_ttml_time(value: &str) -> Option<i64> {
    if is_blank(value) {
        return None;
    }
    let v = trim_java(value);
    let ms: i64 = if v.ends_with("ms") {
        java_double(&v[..v.len() - 2])?.to_long_java()
    } else if v.ends_with("s") {
        (java_double(&v[..v.len() - 1])? * 1000.0).to_long_java()
    } else if v.contains(':') {
        let parts: Vec<&str> = v.split(':').collect();
        match parts.len() {
            3 => {
                let h = java_double(parts[0])?;
                let m = java_double(parts[1])?;
                let s = java_double(parts[2])?;
                ((h * 3600.0 + m * 60.0 + s) * 1000.0).to_long_java()
            }
            2 => {
                let m = java_double(parts[0])?;
                let s = java_double(parts[1])?;
                ((m * 60.0 + s) * 1000.0).to_long_java()
            }
            _ => return None,
        }
    } else {
        return None;
    };
    if ms >= 0 {
        Some(ms)
    } else {
        None
    }
}

/// Java/Kotlin `Double.toLong()`: NaN → 0, ±∞ and out-of-range saturate.
trait ToLongJava {
    fn to_long_java(self) -> i64;
}
impl ToLongJava for f64 {
    fn to_long_java(self) -> i64 {
        self as i64
    }
}

// ---------------------------------------------------------------------------
// joinWordSegments
// ---------------------------------------------------------------------------

fn is_cjk_code(c: u32) -> bool {
    (0x2E80..=0x9FFF).contains(&c)
        || (0xF900..=0xFAFF).contains(&c)
        || (0x3040..=0x30FF).contains(&c)
        || (0xAC00..=0xD7AF).contains(&c)
}

/// Faithful port of `LyricsRepository.joinWordSegments`.
pub(crate) fn join_word_segments(parts: &[String]) -> String {
    if parts.is_empty() {
        return String::new();
    }
    let mut out = String::with_capacity(parts.iter().map(|p| p.len()).sum());
    out.push_str(&parts[0]);
    for part in &parts[1..] {
        let previous = out.chars().last();
        let next = part.chars().next();
        let cjk_pair = previous.is_some_and(|p| is_cjk_code(p as u32))
            && next.is_some_and(|n| is_cjk_code(n as u32));
        if previous.is_some_and(|p| is_letter_or_digit(p))
            && next.is_some_and(|n| is_letter_or_digit(n))
            && !cjk_pair
        {
            out.push(' ');
        }
        out.push_str(part);
    }
    out
}

// ---------------------------------------------------------------------------
// QRC
// ---------------------------------------------------------------------------

/// Faithful port of the `LyricsRepository.qrcResult` per-line loop
/// (minus the title/artist containment filter, which stays in Kotlin).
///
/// `xml` is the RAW provider payload; the `LyricContent="..."` extraction is
/// done here too (same lazy-scan semantics as the Kotlin `qrcContent` regex).
pub fn parse_qrc(xml: &str, duration_ms: i64) -> IslandResult<Vec<WordCue>> {
    if xml.is_empty() {
        return Err(IslandError::EmptyInput);
    }
    if xml.len() > limits::MAX_TEXT_BYTES {
        return Err(IslandError::TooLarge);
    }
    let content = match extract_lyric_content(xml) {
        Some(c) => decode_xml(&c),
        None => return Ok(Vec::new()),
    };
    parse_qrc_content(&content, duration_ms)
}

/// The parsed-content entry point (shared with tests): `content` is already
/// the LyricContent payload after `decodeXml`.
pub fn parse_qrc_content(content: &str, duration_ms: i64) -> IslandResult<Vec<WordCue>> {
    if content.is_empty() {
        return Err(IslandError::EmptyInput);
    }
    if content.len() > limits::MAX_TEXT_BYTES {
        return Err(IslandError::TooLarge);
    }
    let mut cues: Vec<WordCue> = Vec::with_capacity(64);
    for raw in java_lines(content) {
        // Kotlin content.lineSequence() splits on \n, \r\n AND lone \r.
        let line = trim_java(&raw);
        let header = match parse_qrc_header(line) {
            Some(h) => h,
            None => continue,
        };
        let (start, length, _header_end) = header;
        if start < 0 {
            continue;
        }
        // Kotlin: start > durationMs + 2000L — Java long addition wraps.
        if duration_ms > 0 && start > duration_ms.wrapping_add(2000) {
            continue;
        }
        let rest = &line[header.2..];
        let words = scan_qrc_words(rest);
        let joined = if !words.is_empty() {
            let texts: Vec<String> = words.iter().map(|w| w.text.clone()).collect();
            join_word_segments(&texts)
        } else {
            rest.to_string()
        };
        let text = trim_java(&joined).to_string();
        if is_blank(&text) || text.starts_with('[') || is_qrc_credit(&text) {
            continue;
        }
        // Kotlin cueWords = words.filter { it.text.isNotBlank() }.
        let cue_words: Vec<WordTiming> = words
            .into_iter()
            .filter(|w| !is_blank(&w.text))
            .collect();
        let end_ms = if length > 0 {
            Some(start.wrapping_add(length))
        } else {
            None
        };
        cues.push(WordCue {
            text,
            start_ms: start,
            end_ms,
            words: cue_words,
        });
        if cues.len() >= limits::MAX_LINES {
            // Pathological payload protection: Kotlin falls back to its own
            // parser on Err — it never silently truncates differently.
            return Err(IslandError::TooLarge);
        }
    }
    Ok(cues)
}

/// `\[(\d+),(\d+)\]` anchored at the start (Kotlin `Regex("^\\[(\\d+),(\\d+)\\]")`
/// is not multiline, so only index 0 matches). Returns (start, length, end).
/// Overflowing digit runs make Kotlin `toLongOrNull` null → line skipped —
/// the same outcome as returning None here.
fn parse_qrc_header(line: &str) -> Option<(i64, i64, usize)> {
    let b = line.as_bytes();
    if b.first() != Some(&b'[') {
        return None;
    }
    let mut i = 1usize;
    let s0 = i;
    while i < b.len() && b[i].is_ascii_digit() {
        i += 1;
    }
    if i == s0 || i >= b.len() || b[i] != b',' {
        return None;
    }
    let start = line[s0..i].parse::<i64>().ok()?;
    i += 1;
    let l0 = i;
    while i < b.len() && b[i].is_ascii_digit() {
        i += 1;
    }
    if i == l0 || i >= b.len() || b[i] != b']' {
        return None;
    }
    let length = line[l0..i].parse::<i64>().ok()?;
    Some((start, length, i + 1))
}

/// Kotlin `String.lineSequence()` — splits on \n, \r\n and lone \r.
fn java_lines(s: &str) -> Vec<String> {
    let b = s.as_bytes();
    let mut out = Vec::new();
    let mut start = 0usize;
    let mut i = 0usize;
    while i < b.len() {
        match b[i] {
            b'\n' => {
                out.push(s[start..i].to_string());
                i += 1;
                start = i;
            }
            b'\r' => {
                out.push(s[start..i].to_string());
                i += 1;
                if i < b.len() && b[i] == b'\n' {
                    i += 1;
                }
                start = i;
            }
            _ => i += 1,
        }
    }
    out.push(s[start..].to_string());
    out
}

/// `(wordStart,wordEnd)` token with its (start, end) byte range in `rest`.
struct QrcToken {
    range_start: usize,
    range_end: usize,
    a: i64,
    b: i64,
}

fn scan_qrc_tokens(rest: &str) -> Vec<QrcToken> {
    let b = rest.as_bytes();
    let mut out = Vec::new();
    let mut i = 0usize;
    while i < b.len() {
        if b[i] != b'(' {
            i += 1;
            continue;
        }
        let open = i;
        let mut p = i + 1;
        let d1s = p;
        while p < b.len() && b[p].is_ascii_digit() {
            p += 1;
        }
        if p == d1s || p >= b.len() || b[p] != b',' {
            i += 1;
            continue;
        }
        let d1e = p;
        p += 1;
        let d2s = p;
        while p < b.len() && b[p].is_ascii_digit() {
            p += 1;
        }
        if p == d2s || p >= b.len() || b[p] != b')' {
            i += 1;
            continue;
        }
        let d2e = p;
        // Kotlin toLongOrNull on both groups: overflow skips the token but
        // findAll still resumes AFTER it (the loop keeps the cursor).
        let a = match rest[d1s..d1e].parse::<i64>() {
            Ok(v) => v,
            Err(_) => {
                i = d2e + 1;
                continue;
            }
        };
        let bval = match rest[d2s..d2e].parse::<i64>() {
            Ok(v) => v,
            Err(_) => {
                i = d2e + 1;
                continue;
            }
        };
        out.push(QrcToken {
            range_start: open,
            range_end: d2e + 1,
            a,
            b: bval,
        });
        i = d2e + 1;
    }
    out
}

fn scan_qrc_words(rest: &str) -> Vec<WordTiming> {
    let mut words = Vec::new();
    let mut cursor = 0usize;
    for token in scan_qrc_tokens(rest) {
        // Kotlin: text = rest.substring(cursor, token.range.first)
        let text = &rest[cursor..token.range_start];
        // Kotlin: wordStart = toLongOrNull() ?: continue (cursor NOT advanced)
        let word_start = token.a;
        let word_length = token.b; // Kotlin: ?: 0L — regex guarantees digits,
                                   // overflow was handled in the token scan
        if !text.is_empty() {
            words.push(WordTiming {
                text: text.to_string(),
                start_ms: word_start,
                end_ms: Some(word_start.wrapping_add(word_length)),
            });
        }
        cursor = token.range_end;
    }
    words
}

/// `(?i)^(lyrics by|composed by|arranged by|producer)[:：]` — anchored prefix
/// check (containsMatchIn with `^` and no MULTILINE matches only at index 0).
fn is_qrc_credit(text: &str) -> bool {
    let lower = text.to_lowercase();
    const PREFIXES: [&str; 4] = ["lyrics by", "composed by", "arranged by", "producer"];
    for p in PREFIXES {
        if lower.starts_with(p) {
            let rest = &lower[p.len()..];
            if rest.starts_with(':') || rest.starts_with('\u{FF1A}') {
                return true;
            }
        }
    }
    false
}

/// Port of the Kotlin `qrcContent` regex:
/// `(?is)LyricContent="([\s\S]*?)"\s*/?>` — first match, group 1.
/// Lazy `[\s\S]*?` backtracking is reproduced by trying every closing quote
/// position in order until the `\s*/?>` tail matches.
fn extract_lyric_content(xml: &str) -> Option<String> {
    let needle = b"lyriccontent=";
    let b = xml.as_bytes();
    let mut i = 0usize;
    while i + needle.len() <= b.len() {
        if b[i..i + needle.len()].eq_ignore_ascii_case(needle) {
            let mut j = i + needle.len();
            // \s* (Java \s: space, \t, \n, \x0B, \f, \r)
            while j < b.len() && matches!(b[j], b' ' | b'\t' | b'\n' | 0x0b | 0x0c | b'\r') {
                j += 1;
            }
            if j < b.len() && b[j] == b'"' {
                let content_start = j + 1;
                // Try each closing quote (lazy expansion).
                let mut q = content_start;
                while q < b.len() {
                    if b[q] == b'"' {
                        // tail: \s* /? >
                        let mut k = q + 1;
                        while k < b.len()
                            && matches!(b[k], b' ' | b'\t' | b'\n' | 0x0b | 0x0c | b'\r')
                        {
                            k += 1;
                        }
                        let after_slash = if k < b.len() && b[k] == b'/' { k + 1 } else { k };
                        if after_slash < b.len() && b[after_slash] == b'>' {
                            return Some(xml[content_start..q].to_string());
                        }
                        // Not a match: extend the lazy group past this quote.
                    }
                    q += 1;
                }
                // No closing quote/tail from this occurrence: regex would
                // continue scanning from the next position.
            }
        }
        i += 1;
    }
    None
}

// ---------------------------------------------------------------------------
// TTML
// ---------------------------------------------------------------------------

/// Faithful port of the `LyricsRepository.ttmlResult` paragraph loop.
/// `max_lines` = Kotlin `MAX_CACHED_LINES` (0 = unlimited, safety cap applies).
pub fn parse_ttml(ttml: &str, max_lines: usize) -> IslandResult<Vec<WordCue>> {
    if ttml.is_empty() {
        return Err(IslandError::EmptyInput);
    }
    if ttml.len() > limits::MAX_TEXT_BYTES {
        return Err(IslandError::TooLarge);
    }
    let cap = if max_lines == 0 {
        limits::MAX_LINES
    } else {
        max_lines.min(limits::MAX_LINES)
    };
    let mut cues: Vec<WordCue> = Vec::with_capacity(64);
    for (attrs, content) in scan_ttml_elements(ttml, "p") {
        let attr_map = parse_attrs(&attrs);
        // Kotlin: attrs["begin"] ?: attrs["start"]
        let begin_key = attr_map.iter().find(|(k, _)| k == "begin").map(|(_, v)| v.clone());
        let start_src = begin_key.or_else(|| {
            attr_map.iter().find(|(k, _)| k == "start").map(|(_, v)| v.clone())
        });
        let start = match start_src.as_deref().and_then(parse_ttml_time) {
            Some(v) => v,
            None => continue,
        };
        let mut words: Vec<WordTiming> = Vec::new();
        for (span_attrs, span_content) in scan_ttml_elements(&content, "span") {
            let wa = parse_attrs(&span_attrs);
            let ws = match wa.iter().find(|(k, _)| k == "begin").and_then(|(_, v)| parse_ttml_time(v)) {
                Some(v) => v,
                None => continue,
            };
            let we = wa.iter().find(|(k, _)| k == "end").and_then(|(_, v)| parse_ttml_time(v));
            let wt = trim_java(&decode_xml(&strip_any_tags(&span_content))).to_string();
            if is_blank(&wt) {
                continue;
            }
            words.push(WordTiming {
                text: wt,
                start_ms: ws,
                end_ms: we,
            });
        }
        // Preserve whitespace between TTML spans (same rule as Kotlin).
        let raw_text = trim_java(&decode_xml(&strip_any_tags(&content))).to_string();
        let text = if !is_blank(&raw_text) && raw_text.chars().any(is_java_ws) {
            raw_text
        } else {
            let texts: Vec<String> = words.iter().map(|w| w.text.clone()).collect();
            let joined = join_word_segments(&texts);
            if is_blank(&joined) {
                raw_text
            } else {
                joined
            }
        };
        if is_blank(&text) {
            continue;
        }
        let end = attr_map
            .iter()
            .find(|(k, _)| k == "end")
            .and_then(|(_, v)| parse_ttml_time(v));
        cues.push(WordCue {
            text,
            start_ms: start,
            end_ms: end,
            words,
        });
        if cues.len() >= cap {
            break;
        }
    }
    Ok(cues)
}

/// Scans `xml` for `<name ...>...</name>` elements (case-insensitive, like
/// `(?is)<p\b([^>]*)>(.*?)</p>`). Returns (attr_string, content) pairs.
/// `\b` after the tag name: the next char must not be a word char (ASCII \w).
fn scan_ttml_elements(xml: &str, tag: &str) -> Vec<(String, String)> {
    let b = xml.as_bytes();
    let close = format!("</{}>", tag);
    let close_ci = close.to_ascii_lowercase();
    let mut out = Vec::new();
    let mut i = 0usize;
    while i < b.len() {
        if b[i] != b'<' {
            i += 1;
            continue;
        }
        // <tag\b (case-insensitive)
        let name_end = i + 1 + tag.len();
        if name_end > b.len() {
            break;
        }
        if !b[i + 1..name_end].eq_ignore_ascii_case(tag.as_bytes()) {
            i += 1;
            continue;
        }
        if name_end < b.len() && is_ascii_word(b[name_end]) {
            i += 1;
            continue;
        }
        // attrs = [^>]* up to the first '>'
        let gt = match b[i + 1 + tag.len()..].iter().position(|&c| c == b'>') {
            Some(rel) => i + 1 + tag.len() + rel,
            None => break,
        };
        let attrs = &xml[i + 1 + tag.len()..gt];
        // content = .*? up to the first closing tag (case-insensitive).
        let hay = &xml[gt + 1..];
        match find_ci(&xml.as_bytes()[gt + 1..], close_ci.as_bytes()) {
            Some(rel) => {
                out.push((attrs.to_string(), hay[..rel].to_string()));
                i = gt + 1 + rel + close.len();
            }
            None => break,
        }
    }
    out
}

fn is_ascii_word(c: u8) -> bool {
    c.is_ascii_alphanumeric() || c == b'_'
}

/// Case-insensitive substring search over ASCII-encoded needle.
fn find_ci(hay: &[u8], needle_ci: &[u8]) -> Option<usize> {
    if needle_ci.is_empty() || hay.len() < needle_ci.len() {
        return None;
    }
    let first = needle_ci[0].to_ascii_lowercase();
    let mut i = 0usize;
    while i + needle_ci.len() <= hay.len() {
        if hay[i].to_ascii_lowercase() == first
            && hay[i..i + needle_ci.len()]
                .iter()
                .zip(needle_ci.iter())
                .all(|(h, n)| h.to_ascii_lowercase() == *n)
        {
            return Some(i);
        }
        i += 1;
    }
    None
}

/// Port of the Kotlin `ttmlAttr` regex:
/// `([\w:-]+)\s*=\s*["']([^"']+)["']` — non-overlapping, later wins.
/// The map key is the name part after the FIRST ':' (Kotlin substringAfter).
fn parse_attrs(attrs: &str) -> Vec<(String, String)> {
    let b = attrs.as_bytes();
    let mut out: Vec<(String, String)> = Vec::new();
    let mut i = 0usize;
    while i < b.len() {
        // name = [\w:-]+ starting here?
        if !(is_ascii_word(b[i]) || b[i] == b':' || b[i] == b'-') {
            i += 1;
            continue;
        }
        let n0 = i;
        while i < b.len() && (is_ascii_word(b[i]) || b[i] == b':' || b[i] == b'-') {
            i += 1;
        }
        let name = &attrs[n0..i];
        // \s* = \s*
        let mut j = i;
        while j < b.len() && is_java_ws_byte(b[j]) {
            j += 1;
        }
        if j >= b.len() || b[j] != b'=' {
            // Regex would restart the scan one char after the name start.
            i = n0 + 1;
            continue;
        }
        j += 1;
        while j < b.len() && is_java_ws_byte(b[j]) {
            j += 1;
        }
        if j >= b.len() || (b[j] != b'"' && b[j] != b'\'') {
            i = n0 + 1;
            continue;
        }
        let v0 = j + 1;
        let mut k = v0;
        while k < b.len() && b[k] != b'"' && b[k] != b'\'' {
            k += 1;
        }
        if k == v0 || k >= b.len() {
            // [^"']+ requires at least one char; then a closing quote.
            i = n0 + 1;
            continue;
        }
        // b[k] is a quote — the class only needs SOME quote to close.
        let value = &attrs[v0..k];
        // key = name.substringAfter(':') — first ':'.
        let key = match name.find(':') {
            Some(p) => &name[p + 1..],
            None => name,
        };
        // Kotlin associate: later entries overwrite earlier ones.
        if let Some(slot) = out.iter_mut().find(|(k2, _)| *k2 == key) {
            slot.1 = value.to_string();
        } else {
            out.push((key.to_string(), value.to_string()));
        }
        i = k + 1;
    }
    out
}

fn is_java_ws_byte(c: u8) -> bool {
    matches!(c, b' ' | b'\t' | b'\n' | 0x0b | 0x0c | b'\r')
}

/// Port of the Kotlin `anyTag` regex replacement `(?is)<[^>]+>` → "".
/// `<>` (empty) does NOT match and survives, like Kotlin.
pub(crate) fn strip_any_tags(s: &str) -> String {
    if !s.contains('<') {
        return s.to_string();
    }
    let b = s.as_bytes();
    let mut out = String::with_capacity(s.len());
    let mut i = 0usize;
    while i < b.len() {
        if b[i] == b'<' {
            // need [^>]+ then '>' — at least one non-'>' char between.
            let mut j = i + 1;
            while j < b.len() && b[j] != b'>' {
                j += 1;
            }
            if j < b.len() && j > i + 1 {
                i = j + 1;
                continue;
            }
        }
        let start = i;
        i += 1;
        while i < b.len() && (b[i] & 0b1100_0000) == 0b1000_0000 {
            i += 1;
        }
        out.push_str(&s[start..i]);
    }
    out
}

// ---------------------------------------------------------------------------
// Wire encoding (UTF-8, consumed by LyricsParser.decodeCueWire)
// ---------------------------------------------------------------------------

/// Escapes the wire-special characters. Backslash itself first.
pub(crate) fn escape_wire_field(s: &str) -> String {
    let mut out = String::with_capacity(s.len());
    for c in s.chars() {
        match c {
            '\\' => out.push_str("\\\\"),
            '\t' => out.push_str("\\t"),
            '\n' => out.push_str("\\n"),
            '\r' => out.push_str("\\r"),
            '\u{001E}' => out.push_str("\\e"),
            '\u{001F}' => out.push_str("\\f"),
            _ => out.push(c),
        }
    }
    out
}

/// Encodes cues for the JNI crossing. Empty output = parsed with zero cues.
pub fn encode_cue_wire(cues: &[WordCue]) -> String {
    let mut out = String::with_capacity(cues.len() * 96);
    for cue in cues {
        out.push_str(&cue.start_ms.to_string());
        out.push('\t');
        match cue.end_ms {
            Some(v) => out.push_str(&v.to_string()),
            None => {}
        }
        out.push('\t');
        out.push_str(&escape_wire_field(&cue.text));
        out.push('\t');
        for (idx, w) in cue.words.iter().enumerate() {
            if idx > 0 {
                out.push('\u{001E}');
            }
            out.push_str(&escape_wire_field(&w.text));
            out.push('\u{001F}');
            out.push_str(&w.start_ms.to_string());
            out.push('\u{001F}');
            if let Some(v) = w.end_ms {
                out.push_str(&v.to_string());
            }
        }
        out.push('\n');
    }
    out
}

#[cfg(test)]
mod tests {
    use super::*;

    // ---------- decodeXml (sequential semantics) ----------

    #[test]
    fn decode_xml_named_entities() {
        assert_eq!(decode_xml("a &amp; b &lt;c&gt; &quot;d&quot; &apos;e&apos;"), "a & b <c> \"d\" 'e'");
    }

    #[test]
    fn decode_xml_is_sequential_like_kotlin() {
        // Kotlin chain: &amp;lt; -> &lt; -> < (double decode through the chain).
        assert_eq!(decode_xml("&amp;lt;"), "<");
        // &amp;amp; -> replace(&amp;,&) yields "&" + "amp;" = "&amp;" and the
        // chain does NOT re-scan the replacement (single sequential pass),
        // so it stays "&amp;" — same as the Kotlin String.replace chain.
        assert_eq!(decode_xml("&amp;amp;"), "&amp;");
    }

    #[test]
    fn decode_xml_numeric_entities_truncate_to_16_bit() {
        // &#x30; is NOT matched by &#(\d+); and stays verbatim, like Kotlin.
        assert_eq!(decode_xml("&#65;&#x30;"), "A&#x30;");
        assert_eq!(decode_xml("&#65536;"), "\u{0}"); // Int 65536 -> toChar truncates to 16 bits
    }

    #[test]
    fn decode_xml_numeric_overflow_keeps_match_verbatim() {
        let big = format!("&#{};", u32::MAX);
        assert_eq!(decode_xml(&big), big);
    }

    // ---------- parseTtmlTime ----------

    #[test]
    fn ttml_time_forms() {
        assert_eq!(parse_ttml_time("500ms"), Some(500));
        assert_eq!(parse_ttml_time("1.5s"), Some(1500));
        assert_eq!(parse_ttml_time("01:02.5"), Some(62_500));
        assert_eq!(parse_ttml_time("01:00:02.5"), Some(3602_500));
        // Java Double.parseDouble accepts a trailing type suffix AFTER the
        // ms/s branch removed it: "1.5fms" -> "1.5f" -> 1.5 -> toLong() = 1.
        assert_eq!(parse_ttml_time("1.5fms"), Some(1));
        assert_eq!(parse_ttml_time("1.5fs"), Some(1500));
        // "1.5f" alone matches no branch in the Kotlin when{} -> null.
        assert_eq!(parse_ttml_time("1.5f"), None);
        assert_eq!(parse_ttml_time("-1s"), None); // takeIf >= 0
        assert_eq!(parse_ttml_time("123"), None); // no suffix, no colon
        assert_eq!(parse_ttml_time("infms"), None); // Java throws, Rust must not accept
        assert_eq!(parse_ttml_time("NaNms"), Some(0)); // Double.NaN.toLong() == 0
        assert_eq!(parse_ttml_time(""), None);
        assert_eq!(parse_ttml_time("  "), None);
        assert_eq!(parse_ttml_time("1e3ms"), Some(1_000));
    }

    // ---------- joinWordSegments ----------

    #[test]
    fn join_latin_adds_space() {
        let parts = vec!["Hello".to_string(), "world".to_string()];
        assert_eq!(join_word_segments(&parts), "Hello world");
    }

    #[test]
    fn join_cjk_does_not_add_space() {
        let parts = vec!["你".to_string(), "好".to_string(), "世".to_string()];
        assert_eq!(join_word_segments(&parts), "你好世");
    }

    #[test]
    fn join_mixed_cjk_latin() {
        let parts = vec!["你".to_string(), "ok".to_string()];
        // CJK then latin: cjk_pair false for prev-CJK/next-latin, letters -> space
        assert_eq!(join_word_segments(&parts), "你 ok");
    }

    #[test]
    fn join_digits_and_punct() {
        let parts = vec!["1".to_string(), "2".to_string(), "x".to_string()];
        assert_eq!(join_word_segments(&parts), "1 2 x");
        let p2 = vec!["(".to_string(), "x".to_string()];
        assert_eq!(join_word_segments(&p2), "(x"); // '(' is not a letter/digit
    }

    // ---------- QRC ----------

    #[test]
    fn qrc_basic_word_timing() {
        // Word text precedes its timing token; the token marks the END of the
        // word it follows (this is the layout the Kotlin loop parses).
        let content = "[1000,4000]Hel(1000,500)lo(1500,500)\n[6000,2000]wo(6000,2000)rld";
        let cues = parse_qrc_content(content, 0).unwrap();
        assert_eq!(cues.len(), 2);
        assert_eq!(cues[0].text, "Hel lo");
        assert_eq!(cues[0].start_ms, 1000);
        assert_eq!(cues[0].end_ms, Some(5000));
        assert_eq!(cues[0].words.len(), 2);
        assert_eq!(cues[0].words[0].text, "Hel");
        assert_eq!(cues[0].words[0].start_ms, 1000);
        assert_eq!(cues[0].words[0].end_ms, Some(1500));
        assert_eq!(cues[0].words[1].text, "lo");
        assert_eq!(cues[0].words[1].start_ms, 1500);
        assert_eq!(cues[0].words[1].end_ms, Some(2000));
        assert_eq!(cues[1].text, "wo");
        assert_eq!(cues[1].end_ms, Some(8000));
        assert_eq!(cues[1].words.len(), 1);
    }

    #[test]
    fn qrc_trailing_text_after_last_token_is_dropped_like_kotlin() {
        // Kotlin never appends the text after the last token: words stay ["Hel"].
        let cues = parse_qrc_content("[1000,4000](1000,500)Hel(1500,500)lo", 0).unwrap();
        assert_eq!(cues.len(), 1);
        assert_eq!(cues[0].text, "Hel");
        assert_eq!(cues[0].words.len(), 1);
    }

    #[test]
    fn qrc_line_without_header_skipped() {
        let cues = parse_qrc_content("no header here\n[0,100]a(0,10)", 0).unwrap();
        assert_eq!(cues.len(), 1);
        assert_eq!(cues[0].text, "a");
    }

    #[test]
    fn qrc_beyond_duration_plus_2000_skipped() {
        let cues = parse_qrc_content("[7000,100](7000,100)a", 4000).unwrap();
        assert!(cues.is_empty());
        let ok = parse_qrc_content("[6000,100](6000,100)a", 4000).unwrap();
        assert_eq!(ok.len(), 1); // 6000 == 4000 + 2000, not >
    }

    #[test]
    fn qrc_overflowing_token_skipped_cursor_kept() {
        // Overflowing word start: Kotlin `?: continue` keeps the cursor at 0,
        // so the second token's text includes the raw first token + "a".
        let content = "[0,100](99999999999999999999,50)a(0,10)b";
        let cues = parse_qrc_content(content, 0).unwrap();
        assert_eq!(cues.len(), 1);
        assert_eq!(cues[0].text, "(99999999999999999999,50)a");
        assert_eq!(cues[0].words.len(), 1);
        assert_eq!(cues[0].words[0].text, "(99999999999999999999,50)a");
        assert_eq!(cues[0].words[0].start_ms, 0);
        assert_eq!(cues[0].words[0].end_ms, Some(10));
    }

    #[test]
    fn qrc_overflowing_header_skipped() {
        let cues = parse_qrc_content("[99999999999999999999,100]x\n[0,100]a(0,10)", 0).unwrap();
        assert_eq!(cues.len(), 1);
        assert_eq!(cues[0].text, "a");
    }

    #[test]
    fn qrc_credit_and_metadata_lines_skipped() {
        let content = "[0,100]lyrics by: someone(0,10)X\n[0,100]Producer: x(0,10)Y\n[0,100][tag](0,10)Z\n[0,100]real(0,10)Q";
        let cues = parse_qrc_content(content, 0).unwrap();
        assert_eq!(cues.len(), 1);
        assert_eq!(cues[0].text, "real");
    }

    #[test]
    fn qrc_blank_and_credit_fullwidth_colon() {
        let content = "[0,100]composed by：X(0,10)Y\n[0,100]  (0,10)A\n[0,100]a(0,10)";
        let cues = parse_qrc_content(content, 0).unwrap();
        assert_eq!(cues.len(), 1);
        assert_eq!(cues[0].text, "a");
    }

    #[test]
    fn qrc_zero_length_no_end() {
        let cues = parse_qrc_content("[100,0]text", 0).unwrap();
        assert_eq!(cues.len(), 1);
        assert_eq!(cues[0].end_ms, None);
        assert_eq!(cues[0].words.len(), 0);
    }

    #[test]
    fn qrc_extraction_from_xml() {
        let xml = "<qq qrc=\"1\" LyricContent=\"[0,100]hello&amp;world(0,10)\" />";
        let cues = parse_qrc(xml, 0).unwrap();
        assert_eq!(cues.len(), 1);
        assert_eq!(cues[0].text, "hello&world");
    }

    #[test]
    fn qrc_extraction_case_insensitive_and_slash_tail() {
        let xml = "x lyriccontent=\"[0,100]hi(0,10)\" />";
        let cues = parse_qrc(xml, 0).unwrap();
        assert_eq!(cues.len(), 1);
        assert_eq!(cues[0].text, "hi");
    }

    #[test]
    fn qrc_no_content_is_empty_not_error() {
        let cues = parse_qrc("<nothing=\"here\"/>", 0).unwrap();
        assert!(cues.is_empty());
    }

    // ---------- TTML ----------

    #[test]
    fn ttml_basic_paragraphs_and_spans() {
        let ttml = "<tt><p begin=\"0:01.000\" end=\"0:02.000\">\
            <span begin=\"0:01.000\" end=\"0:01.500\">He</span>\
            <span begin=\"0:01.500\" end=\"0:02.000\">llo</span></p>\
            <p begin=\"1.5s\" end=\"2s\">second line</p></tt>";
        let cues = parse_ttml(ttml, 600).unwrap();
        assert_eq!(cues.len(), 2);
        assert_eq!(cues[0].start_ms, 1000);
        assert_eq!(cues[0].end_ms, Some(2000));
        assert_eq!(cues[0].words.len(), 2);
        assert_eq!(cues[0].words[0].text, "He");
        assert_eq!(cues[0].words[0].end_ms, Some(1500));
        // rawText "Hello" has NO whitespace, so Kotlin uses the join branch —
        // text becomes "He llo", not "Hello".
        assert_eq!(cues[0].text, "He llo");
        assert_eq!(cues[1].start_ms, 1500);
        assert_eq!(cues[1].text, "second line");
        assert!(cues[1].words.is_empty());
    }

    #[test]
    fn ttml_whitespace_between_spans_is_preserved() {
        let ttml = "<p begin=\"0.5s\"><span begin=\"0.5s\">word1</span> <span begin=\"0.7s\">word2</span></p>";
        let cues = parse_ttml(ttml, 600).unwrap();
        assert_eq!(cues.len(), 1);
        assert_eq!(cues[0].text, "word1 word2");
    }

    #[test]
    fn ttml_start_attribute_fallback_and_namespace_keys() {
        let ttml = "<p ttm:role=\"x\" start=\"1s\">a</p><p begin=\"2s\">b</p>";
        let cues = parse_ttml(ttml, 600).unwrap();
        assert_eq!(cues.len(), 2);
        assert_eq!(cues[0].start_ms, 1000);
        assert_eq!(cues[1].start_ms, 2000);
    }

    #[test]
    fn ttml_later_duplicate_attr_wins() {
        let ttml = "<p begin=\"9s\" begin=\"1s\">a</p>";
        let cues = parse_ttml(ttml, 600).unwrap();
        assert_eq!(cues[0].start_ms, 1000);
    }

    #[test]
    fn ttml_bad_or_missing_begin_skips_paragraph() {
        let ttml = "<p begin=\"xxx\">a</p><p end=\"1s\">b</p><p begin=\"1s\">ok</p>";
        let cues = parse_ttml(ttml, 600).unwrap();
        assert_eq!(cues.len(), 1);
        assert_eq!(cues[0].text, "ok");
    }

    #[test]
    fn ttml_entities_and_inner_tags_in_span() {
        let ttml = "<p begin=\"1s\"><span begin=\"1s\">a&amp;<b>b</b></span></p>";
        let cues = parse_ttml(ttml, 600).unwrap();
        assert_eq!(cues[0].words[0].text, "a&b");
        assert_eq!(cues[0].text, "a&b");
    }

    #[test]
    fn ttml_cap_limits_cues() {
        let mut ttml = String::new();
        for i in 0..10 {
            ttml.push_str(&format!("<p begin=\"{}.0s\">l{}</p>", i, i));
        }
        let cues = parse_ttml(&ttml, 5).unwrap();
        assert_eq!(cues.len(), 5);
    }

    #[test]
    fn ttml_word_without_begin_or_blank_text_skipped() {
        let ttml = "<p begin=\"1s\"><span end=\"2s\">x</span><span begin=\"1s\"> </span><span begin=\"1s\">y</span></p>";
        let cues = parse_ttml(ttml, 600).unwrap();
        assert_eq!(cues.len(), 1);
        assert_eq!(cues[0].words.len(), 1);
        assert_eq!(cues[0].words[0].text, "y");
    }

    #[test]
    fn ttml_unclosed_paragraph_matches_across_like_kotlin_regex() {
        let ttml = "<p begin=\"1s\">open...<p begin=\"2s\">done</p>";
        // The Kotlin regex is LAZY up to the FIRST </p>: the first <p matches
        // with content spanning the nested tag — the scanner does the same.
        let cues = parse_ttml(ttml, 600).unwrap();
        assert_eq!(cues.len(), 1);
        assert_eq!(cues[0].text, "open...done");
    }

    // ---------- strip_any_tags / wire ----------

    #[test]
    fn strip_tags_matches_kotlin_anytag() {
        assert_eq!(strip_any_tags("a<b>cd</b>e"), "acde");
        assert_eq!(strip_any_tags("keep<>this"), "keep<>this"); // <> does not match [^>]+
        assert_eq!(strip_any_tags("un < finished"), "un < finished");
        assert_eq!(strip_any_tags("<x> <y>a"), " a");
    }

    #[test]
    fn wire_round_trip_escapes() {
        let cue = WordCue {
            text: "a\tb\nc\\d\u{1F}e".to_string(),
            start_ms: 100,
            end_ms: None,
            words: vec![WordTiming {
                text: "w\u{1E}x".to_string(),
                start_ms: 100,
                end_ms: Some(200),
            }],
        };
        let wire = encode_cue_wire(&[cue]);
        assert_eq!(
            wire,
            "100\t\ta\\tb\\nc\\\\d\\fe\tw\\ex\u{1F}100\u{1F}200\n"
        );
    }

    #[test]
    fn empty_and_oversized_inputs() {
        assert_eq!(parse_qrc("", 0), Err(IslandError::EmptyInput));
        assert_eq!(parse_ttml("", 0), Err(IslandError::EmptyInput));
        let big = "x".repeat(limits::MAX_TEXT_BYTES + 1);
        assert_eq!(parse_qrc(&big, 0), Err(IslandError::TooLarge));
        assert_eq!(parse_ttml(&big, 0), Err(IslandError::TooLarge));
    }
}
