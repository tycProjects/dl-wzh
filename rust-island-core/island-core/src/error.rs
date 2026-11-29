//! Error type shared by the pure core. JNI layers map these to the sentinel
//! values documented in `kotlin/com/android/island/native/*`.

use std::fmt;

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
#[non_exhaustive]
pub enum IslandError {
    /// Input was null / empty where it must not be.
    EmptyInput,
    /// Input exceeded a hard cap ([`crate::limits`]).
    TooLarge,
    /// Buffer shorter than width*height*4 (RGBA) or stride mismatch.
    BufferTooSmall,
    /// Argument out of range (width/height <= 0, etc.).
    InvalidArgument,
    /// UTF-8 / text encoding problem in the input.
    InvalidText,
}

impl fmt::Display for IslandError {
    fn fmt(&self, f: &mut fmt::Formatter<'_>) -> fmt::Result {
        let msg = match self {
            IslandError::EmptyInput => "empty input",
            IslandError::TooLarge => "input exceeds native cap",
            IslandError::BufferTooSmall => "pixel buffer smaller than declared geometry",
            IslandError::InvalidArgument => "invalid argument",
            IslandError::InvalidText => "input is not valid UTF-8 text",
        };
        f.write_str(msg)
    }
}

impl std::error::Error for IslandError {}

pub type IslandResult<T> = Result<T, IslandError>;
