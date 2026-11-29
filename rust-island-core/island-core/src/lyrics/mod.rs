//! Lyrics text pipeline — the Rust side of the STAGE 174 migration.
//!
//! `parse_lrc` is a faithful port of `LyricsRepository.parse()` (Kotlin):
//! identical acceptance/rejection semantics so the native path can never
//! change what the user sees. Differences vs the Kotlin source are limited
//! to performance: no regex engine, one linear scan per line.
//!
//! Ported semantics (line refs = LyricsRepository.kt):
//! - First `[offset:+-ms]` tag ANYWHERE in the text shifts every line
//!   (`(lineMs - offsetMs).coerceAtLeast(0)`, positive offset = earlier).
//! - A line without any candidate time tag is skipped.
//! - Candidate vs full-tag count mismatch, seconds >= 60, malformed values or
//!   a timestamp smaller than the previous one reject the WHOLE file
//!   (Kotlin returns an empty list; represented here as Ok(vec![])).
//! - Duplicate timestamps are kept, output stays in file order (no sort).
//! - Inline word tags `<mm:ss(.fff)?>` are removed; runs of >= 2 ASCII
//!   whitespace collapse to one space; the string is trimmed.
//!
//! The provider scoring helpers (same_name / score_candidate) mirror the
//! pickLrclib intent: exact normalised name match first, then duration.

pub mod word;

pub use word::{encode_cue_wire, parse_qrc, parse_ttml, WordCue, WordTiming};

use crate::error::{IslandError, IslandResult};
use crate::limits;

/// One timed lyric line (Kotlin `core.LyricLine(timeMs, text)`).
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct LrcLine {
    pub time_ms: i64,
    pub text: String,
}

// -------------------------------------------------------------------------------------------
// LRC — faithful port of LyricsRepository.parse()
// -------------------------------------------------------------------------------------------

pub fn parse_lrc(text: &str) -> IslandResult<Vec<LrcLine>> {
    if text.len() > limits::MAX_TEXT_BYTES {
        return Err(IslandError::TooLarge);
    }
    if text.is_empty() {
        return Err(IslandError::EmptyInput);
    }
    let offset_ms = find_offset_tag(text);
    let mut out: Vec<LrcLine> = Vec::with_capacity(64);
    let mut output_bytes = 0usize;
    let mut previous_raw_time: i64 = -1;

    for raw in text.lines() {
        let matches = scan_line_tags(raw);
        // Every tag the scanner accepts is at least a candidate tag.
        let candidates = matches.len();
        let full_tags: Vec<&LineTag> = matches.iter().filter(|m| m.is_time_tag).collect();
        if candidates == 0 {
            continue; // no candidate tag on this line -> skip (Kotlin: candidates.isEmpty())
        }
        if full_tags.len() != candidates {
            // Malformed clock tag (e.g. [00:01.] or 4 fraction digits): Kotlin returns
            // an empty list — the whole file is rejected.
            return Ok(Vec::new());
        }
        // Text starts after the LAST full tag (Kotlin: tags.last().range.last + 1).
        let text_start = full_tags.last().unwrap().end;
        let mut body = strip_word_tags(&raw[text_start..]);
        collapse_ws(&mut body);
        let body = body.trim().to_string();
        if body.is_empty() {
            continue;
        }
        for m in &full_tags {
            let minutes = m.minutes;
            let seconds_token = &m.seconds_token;
            // secondsWhole: token before '.' or ':' (Kotlin substringBefore chain).
            let seconds_whole = seconds_token
                .split(['.', ':'])
                .next()
                .unwrap_or(seconds_token);
            let seconds_whole: i64 = match seconds_whole.parse() {
                Ok(v) => v,
                Err(_) => return Ok(Vec::new()),
            };
            if !(0..=59).contains(&seconds_whole) {
                return Ok(Vec::new());
            }
            // seconds = token.replace(':', '.').toDouble(); reject >= 60.
            let seconds: f64 = match seconds_token.replace(":", ".").parse() {
                Ok(v) => v,
                Err(_) => return Ok(Vec::new()),
            };
            if seconds >= 60.0 {
                return Ok(Vec::new());
            }
            let line_ms = minutes * 60_000 + (seconds * 1000.0) as i64;
            // Monotonicity check on RAW timestamps (before the offset shift).
            if line_ms < previous_raw_time {
                return Ok(Vec::new());
            }
            previous_raw_time = line_ms;
            let shifted_time = (line_ms - offset_ms).max(0);
            let added_bytes = shifted_time.to_string().len().saturating_add(body.len()).saturating_add(2);
            if out.len() >= limits::MAX_LINES ||
                output_bytes.saturating_add(added_bytes) > limits::MAX_WIRE_BYTES {
                // Match the Kotlin parser's rejected-document sentinel. Never allow a
                // single repeated-tag line to multiply a multi-megabyte lyric body thousands of times.
                return Ok(Vec::new());
            }
            output_bytes = output_bytes.saturating_add(added_bytes);
            out.push(LrcLine {
                time_ms: shifted_time,
                text: body.clone(),
            });
        }
    }
    Ok(out)
}

/// One scanned tag. Every tag the scanner accepts is a valid *candidate*
/// (`\[(\d{1,3}):(\d{1,2})(?:[.:](\d*))?]'` shape); `is_time_tag` additionally
/// says the stricter full form `\[(\d{1,3}):(\d{1,2}(?:[.:]\d{1,3})?)]` matched.
struct LineTag {
    /// Byte index just past the closing ']'.
    end: usize,
    minutes: i64,
    seconds_token: String,
    is_time_tag: bool,
}

/// Scans one line for non-overlapping `[mm:ss(.frac)]` tags, replicating the
/// two Kotlin `findAll` scans in a single pass (greedy digit runs; regex
/// backtracking can never rescue a shorter run here because a shorter run
/// would end mid-digit, i.e. before a digit, not before ':' or ']').
fn scan_line_tags(s: &str) -> Vec<LineTag> {
    let b = s.as_bytes();
    let mut out = Vec::new();
    let mut i = 0usize;
    while i < b.len() {
        if b[i] != b'[' {
            i += 1;
            continue;
        }
        match try_tag(b, i) {
            Some(m) => {
                i = m.end;
                out.push(m);
            }
            None => i += 1,
        }
    }
    out
}

fn try_tag(b: &[u8], start: usize) -> Option<LineTag> {
    let mut i = start + 1;
    // minutes: 1..=3 digits
    let m0 = i;
    while i < b.len() && i - m0 < 3 && b[i].is_ascii_digit() {
        i += 1;
    }
    if i == m0 {
        return None;
    }
    let minutes_str = ascii_str(b, m0, i);
    if i >= b.len() || b[i] != b':' {
        return None;
    }
    let minutes: i64 = minutes_str.parse().ok()?;
    i += 1;
    // seconds digits: 1..=2
    let s0 = i;
    while i < b.len() && i - s0 < 2 && b[i].is_ascii_digit() {
        i += 1;
    }
    if i == s0 {
        return None;
    }
    let sec_end = i;
    // Optional separator + fraction (candidate: any number of digits; full tag: 1..=3).
    let mut frac_any_close: Option<usize> = None; // ']' position when >= 0 digits
    if i < b.len() && (b[i] == b'.' || b[i] == b':') {
        let f0 = i + 1;
        let mut f = f0;
        while f < b.len() && b[f].is_ascii_digit() {
            f += 1;
        }
        if f < b.len() && b[f] == b']' {
            frac_any_close = Some(f);
            let n = f - f0;
            let is_time = (1..=3).contains(&n);
            if is_time {
                return Some(LineTag {
                    end: f + 1,
                    minutes,
                    seconds_token: ascii_str(b, s0, f).to_string(),
                    is_time_tag: true,
                });
            }
        }
    }
    // Full-tag close without separator: ']' right after the seconds digits.
    if i < b.len() && b[i] == b']' {
        return Some(LineTag {
            end: i + 1,
            minutes,
            seconds_token: ascii_str(b, s0, sec_end).to_string(),
            is_time_tag: true,
        });
    }
    // Candidate-only close (fraction present with 0 or >3 digits).
    if let Some(f) = frac_any_close {
        return Some(LineTag {
            end: f + 1,
            minutes,
            seconds_token: ascii_str(b, s0, f).to_string(),
            is_time_tag: false,
        });
    }
    None
}

/// ASCII slice helper; the scanner only produces ASCII-boundary ranges.
fn ascii_str<'a>(b: &'a [u8], a: usize, z: usize) -> &'a str {
    debug_assert!(b[a..z].is_ascii());
    std::str::from_utf8(&b[a..z]).unwrap_or("")
}

/// First `[offset:+-ms]` tag anywhere in the text (Kotlin: offsetTag.find on
/// the whole input, IGNORE_CASE). Malformed/missing -> 0.
fn find_offset_tag(text: &str) -> i64 {
    let b = text.as_bytes();
    let needle = b"[offset:";
    let mut i = 0usize;
    while i + needle.len() <= b.len() {
        if b[i..i + needle.len()].eq_ignore_ascii_case(needle) {
            let mut j = i + needle.len();
            // \s* — Java regex \s is ASCII-only.
            while j < b.len() && matches!(b[j], b' ' | b'\t' | b'\r' | 0x0b | 0x0c) {
                j += 1;
            }
            let (sign, digits_start) = match b.get(j) {
                Some(b'+') => (1i64, j + 1),
                Some(b'-') => (-1i64, j + 1),
                _ => (1i64, j),
            };
            let d0 = digits_start;
            let mut d = d0;
            while d < b.len() && b[d].is_ascii_digit() {
                d += 1;
            }
            if d > d0 && d < b.len() && b[d] == b']' {
                if let Ok(v) = text[d0..d].parse::<i64>() {
                    return sign * v;
                }
                return 0;
            }
        }
        i += 1;
    }
    0
}

/// Removes inline word tags `<mm:ss(.fff)?>` (Kotlin `wordTag` regex shape).
fn strip_word_tags(s: &str) -> String {
    if !s.contains('<') {
        return s.to_string();
    }
    let b = s.as_bytes();
    let mut out = String::with_capacity(s.len());
    let mut i = 0usize;
    while i < b.len() {
        if b[i] == b'<' {
            if let Some(end) = try_word_tag_close(b, i) {
                i = end;
                continue;
            }
        }
        // Copy one UTF-8 scalar (multi-byte chars never start with '<').
        let ch_start = i;
        i += 1;
        while i < b.len() && (b[i] & 0b1100_0000) == 0b1000_0000 {
            i += 1;
        }
        out.push_str(&s[ch_start..i]);
    }
    out
}

/// `<\d{1,3}:\d{1,2}(?:[.:]\d{1,3})?>` -> index just past '>' when the shape matches.
fn try_word_tag_close(b: &[u8], start: usize) -> Option<usize> {
    let mut i = start + 1;
    let m0 = i;
    while i < b.len() && i - m0 < 3 && b[i].is_ascii_digit() {
        i += 1;
    }
    if i == m0 || i >= b.len() || b[i] != b':' {
        return None;
    }
    i += 1;
    let s0 = i;
    while i < b.len() && i - s0 < 2 && b[i].is_ascii_digit() {
        i += 1;
    }
    if i == s0 {
        return None;
    }
    if i < b.len() && (b[i] == b'.' || b[i] == b':') {
        let f0 = i + 1;
        let mut f = f0;
        while f < b.len() && f - f0 < 3 && b[f].is_ascii_digit() {
            f += 1;
        }
        if f == f0 || f >= b.len() || b[f] != b'>' {
            return None;
        }
        return Some(f + 1);
    }
    if i < b.len() && b[i] == b'>' {
        return Some(i + 1);
    }
    None
}

/// Collapses runs of >= 2 ASCII whitespace (Java regex `\s{2,}`) to one space.
/// Single whitespace chars are kept as-is — same as the Kotlin source.
fn collapse_ws(s: &mut String) {
    if !needs_collapse(s.as_bytes()) {
        return;
    }
    let chars: Vec<char> = s.chars().collect();
    let mut out = String::with_capacity(s.len());
    let mut idx = 0usize;
    while idx < chars.len() {
        if is_java_ws(chars[idx]) {
            let start = idx;
            while idx < chars.len() && is_java_ws(chars[idx]) {
                idx += 1;
            }
            if idx - start >= 2 {
                out.push(' ');
            } else {
                out.push(chars[start]);
            }
        } else {
            out.push(chars[idx]);
            idx += 1;
        }
    }
    *s = out;
}

fn is_java_ws(c: char) -> bool {
    matches!(c, ' ' | '\t' | '\n' | '\u{000B}' | '\u{000C}' | '\r')
}

fn needs_collapse(b: &[u8]) -> bool {
    let mut prev_ws = false;
    for &c in b {
        let ws = matches!(c, b' ' | b'\t' | b'\n' | 0x0b | 0x0c | b'\r');
        if ws && prev_ws {
            return true;
        }
        prev_ws = ws;
    }
    false
}

// -------------------------------------------------------------------------------------------
// TTML / generic XML stripping (used by LyricsParser.stripTtml; QRC/TTML word
// timing itself stays in Kotlin because the UI consumes word cues directly).
// -------------------------------------------------------------------------------------------

/// Removes XML tags (`<..>`) and decodes the standard entities. One pass, no
/// regex, no DOM.
pub fn strip_ttml(text: &str) -> IslandResult<String> {
    if text.len() > limits::MAX_TEXT_BYTES {
        return Err(IslandError::TooLarge);
    }
    if text.is_empty() {
        return Err(IslandError::EmptyInput);
    }
    let mut out = String::with_capacity(text.len().min(64 * 1024));
    let bytes = text.as_bytes();
    let mut i = 0usize;
    while i < bytes.len() {
        match bytes[i] {
            b'<' => match text[i..].find('>') {
                Some(rel) => i += rel + 1,
                None => break,
            },
            b'&' => {
                let (decoded, consumed) = decode_entity(&text[i..]);
                if consumed == 0 {
                    out.push('&');
                    i += 1;
                } else {
                    if let Some(c) = decoded {
                        out.push(c);
                    }
                    i += consumed;
                }
            }
            _ => {
                let start = i;
                i += 1;
                while i < bytes.len() && (bytes[i] & 0b1100_0000) == 0b1000_0000 {
                    i += 1;
                }
                // SAFETY: start..i is exactly one UTF-8 scalar value.
                out.push_str(&text[start..i]);
            }
        }
    }
    Ok(out)
}

/// `&..;` at the start of `s` -> (char, consumed). `consumed == 0` = not an entity.
fn decode_entity(s: &str) -> (Option<char>, usize) {
    let semi = match s.find(';') {
        Some(i) if i <= 10 => i,
        _ => return (None, 0),
    };
    let body = &s[1..semi];
    if let Some(num) = body.strip_prefix("#x").or_else(|| body.strip_prefix("#X")) {
        if let Ok(cp) = u32::from_str_radix(num, 16) {
            if let Some(c) = char::from_u32(cp) {
                return (Some(c), semi + 1);
            }
        }
        return (None, 0);
    }
    if let Some(num) = body.strip_prefix('#') {
        if let Ok(cp) = num.parse::<u32>() {
            if let Some(c) = char::from_u32(cp) {
                return (Some(c), semi + 1);
            }
        }
        return (None, 0);
    }
    let c = match body {
        "amp" => Some('&'),
        "lt" => Some('<'),
        "gt" => Some('>'),
        "quot" => Some('"'),
        "apos" => Some('\''),
        "nbsp" => Some(' '),
        _ => None,
    };
    if c.is_some() {
        (c, semi + 1)
    } else {
        (None, 0)
    }
}

// -------------------------------------------------------------------------------------------
// Provider candidate scoring (pickLrclib equivalent; kept for future modules)
// -------------------------------------------------------------------------------------------

/// Lowercases and keeps alphanumeric chars (Kotlin `lowercase().filter { isLetterOrDigit }`).
pub fn normalize_for_compare(s: &str) -> String {
    s.chars()
        .filter(|c| c.is_alphanumeric())
        .flat_map(|c| c.to_lowercase())
        .collect()
}

/// True when two names match after normalisation.
pub fn same_name(a: &str, b: &str) -> bool {
    let na = normalize_for_compare(a);
    let nb = normalize_for_compare(b);
    !na.is_empty() && na == nb
}

/// Scores one provider candidate; higher is better. Title match dominates,
/// duration penalty saturates at 5 s (mirrors the sameName gate + closest
/// duration step of pickLrclib).
pub fn score_candidate(
    title: &str,
    artist: &str,
    candidate_title: &str,
    candidate_artist: &str,
    duration_ms: i64,
    candidate_duration_ms: i64,
) -> i32 {
    let mut score: i32 = 0;
    if same_name(title, candidate_title) {
        score += 100;
    } else {
        let t = normalize_for_compare(title);
        let c = normalize_for_compare(candidate_title);
        if !t.is_empty() && (c.contains(&t) || t.contains(&c)) {
            score += 40;
        }
    }
    if same_name(artist, candidate_artist) {
        score += 50;
    }
    if duration_ms > 0 && candidate_duration_ms > 0 {
        let diff = (duration_ms - candidate_duration_ms).abs();
        score -= diff.clamp(0, 5_000) as i32 / 100;
    }
    score
}

#[cfg(test)]
mod tests {
    use super::*;

    // ---------- faithful-port behaviour (mirrors LyricsRepository.parse) ----------

    #[test]
    fn basic_lrc_in_order() {
        let out = parse_lrc("[ti:Song]\n[00:12.50]First line\n[01:02.3]Second").unwrap();
        assert_eq!(out.len(), 2);
        assert_eq!(out[0].time_ms, 12_500);
        assert_eq!(out[0].text, "First line");
        assert_eq!(out[1].time_ms, 62_300);
    }

    #[test]
    fn multi_tag_line_keeps_duplicates_in_order() {
        let out = parse_lrc("[00:01.00][00:05.00]Chorus").unwrap();
        assert_eq!(out.len(), 2);
        assert_eq!(out[0].time_ms, 1_000);
        assert_eq!(out[1].time_ms, 5_000);
        assert_eq!(out[1].text, "Chorus");
    }

    #[test]
    fn offset_tag_from_whole_file() {
        let out = parse_lrc("[offset:1000]\n[00:01.00][00:05.00]Chorus\n[00:10.00]Bridge").unwrap();
        assert_eq!(out[0].time_ms, 0);
        assert_eq!(out[1].time_ms, 4_000);
        assert_eq!(out[2].time_ms, 9_000);
        let neg = parse_lrc("[offset:-500]\n[00:01.00]A").unwrap();
        assert_eq!(neg[0].time_ms, 1_500);
    }

    #[test]
    fn offset_never_negative() {
        let out = parse_lrc("[offset:5000]\n[00:01.00]A").unwrap();
        assert_eq!(out[0].time_ms, 0);
    }

    #[test]
    fn out_of_order_rejects_whole_file() {
        let out = parse_lrc("[00:02.00]B\n[00:01.00]A").unwrap();
        assert!(out.is_empty());
    }

    #[test]
    fn malformed_clock_rejects_whole_file() {
        // seconds >= 60
        assert!(parse_lrc("[00:78.20]ok\n[00:01.00]a").unwrap().is_empty());
        // candidate without fraction digits ([00:01.]) is not a full tag
        assert!(parse_lrc("[00:01.]x").unwrap().is_empty());
        // 4 fraction digits: candidate but not a full tag
        assert!(parse_lrc("[00:01.1234]x").unwrap().is_empty());
    }

    #[test]
    fn separator_seconds_token_is_accepted_like_kotlin() {
        // Kotlin accepts [00:59:60]: token "59:60" -> whole "59" ok, 59.6 s < 60.
        let out = parse_lrc("[00:59:60]x").unwrap();
        assert_eq!(out.len(), 1);
        assert_eq!(out[0].time_ms, 59_600);
    }

    #[test]
    fn garbage_lines_are_skipped_not_rejected() {
        let out = parse_lrc("no tags here\n[99:00.00]ok\n[00:aa]bad\n[]\n").unwrap();
        assert_eq!(out.len(), 1);
        assert_eq!(out[0].time_ms, 5_940_000);
    }

    #[test]
    fn word_tags_and_whitespace_like_kotlin() {
        let out = parse_lrc("[00:01.00]<00:01.00>Hell<00:01.50>o   world").unwrap();
        assert_eq!(out[0].text, "Hello world");
        // single whitespace is NOT collapsed (Java \s{2,})
        let t = parse_lrc("[00:01.00]a\u{0009}b  c").unwrap();
        assert_eq!(t[0].text, "a\u{0009}b c");
        // unknown angle brackets survive (wordTag shape only)
        let u = parse_lrc("[00:01.00]love <3 you").unwrap();
        assert_eq!(u[0].text, "love <3 you");
    }

    #[test]
    fn separator_colon_fraction_and_truncation() {
        // [00:01:5] -> seconds token "01:5" -> 1.5 s -> 1500 ms
        let out = parse_lrc("[00:01:5]A").unwrap();
        assert_eq!(out[0].time_ms, 1_500);
        // truncation like Kotlin toDouble().toLong()
        let t = parse_lrc("[00:01.999]A").unwrap();
        assert_eq!(t[0].time_ms, 1_999);
    }

    #[test]
    fn empty_and_large_inputs() {
        assert_eq!(parse_lrc(""), Err(IslandError::EmptyInput));
        let big = "x".repeat(limits::MAX_TEXT_BYTES + 1);
        assert_eq!(parse_lrc(&big), Err(IslandError::TooLarge));
        // no tags at all -> empty result (valid, not an error)
        assert!(parse_lrc("just text").unwrap().is_empty());

        // Pathological files are rejected before producing unbounded cue vectors.
        let mut too_many = String::new();
        for i in 0..=limits::MAX_LINES {
            too_many.push_str(&format!("[{:02}:{:02}.00]x\n", i / 60, i % 60));
        }
        assert!(parse_lrc(&too_many).unwrap().is_empty());

        // One line with many timestamps would otherwise clone the same large body per cue.
        let mut repeated = String::new();
        for i in 0..1_000 {
            repeated.push_str(&format!("[{:02}:{:02}.00]", i / 60, i % 60));
        }
        repeated.push_str(&"x".repeat(10_000));
        assert!(parse_lrc(&repeated).unwrap().is_empty());
    }

    // ---------- TTML / scoring ----------

    #[test]
    fn ttml_strip_and_entities() {
        let doc = "<p>&amp;Hello <b>world</b>&#33; &#x27;ok&#x27;</p>";
        assert_eq!(strip_ttml(doc).unwrap(), "&Hello world! 'ok'");
    }

    #[test]
    fn ttml_unterminated_tag_is_dropped() {
        assert_eq!(strip_ttml("a <unclosed").unwrap(), "a ");
    }

    #[test]
    fn normalise_matches_kotlin_semantics() {
        assert!(same_name("Song Title!", "song  title"));
        assert!(!same_name("Song", ""));
        assert_eq!(normalize_for_compare("Ärger 2"), "ärger2");
    }

    #[test]
    fn scoring_prefers_exact_name_and_close_duration() {
        let exact = score_candidate("Same", "Artist", "Same", "Artist", 200_000, 201_000);
        let off = score_candidate("Same", "Artist", "Same", "Artist", 200_000, 250_000);
        let diff = score_candidate("Other", "Artist", "Same", "Artist", 200_000, 200_000);
        assert!(exact > off);
        assert!(off > diff);
        assert!(exact > 0);
    }
}
