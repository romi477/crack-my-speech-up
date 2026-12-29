//! JNI bridge between the app and tinyasr. The Kotlin side is `NativeAsr` in Recognizer.kt.

use jni::errors::ThrowRuntimeExAndDefault;
use jni::objects::{JByteArray, JObject, JShortArray, JString};
use jni::sys::jlong;
use jni::{Env, EnvUnowned};
use tinyasr::{DEFAULT_BEAM, Files, Models, SAMPLE_RATE, Transcription, Word};

/// Thrown to Kotlin as a RuntimeException with this message.
#[derive(Debug)]
struct BridgeError(String);

impl std::fmt::Display for BridgeError {
    fn fmt(&self, f: &mut std::fmt::Formatter) -> std::fmt::Result {
        f.write_str(&self.0)
    }
}

impl std::error::Error for BridgeError {}

impl From<jni::errors::Error> for BridgeError {
    fn from(e: jni::errors::Error) -> Self {
        BridgeError(e.to_string())
    }
}

type Result<T> = std::result::Result<T, BridgeError>;

/// Recognizes a finished 16 kHz mono recording. Without speech, the text is empty.
pub fn transcribe(models: &Models, pcm: &[i16], lang: &str) -> std::result::Result<String, String> {
    let mut transcription = Transcription::new(models, lang, DEFAULT_BEAM)?;
    let mut text = String::new();
    // One second at a time: tinyasr drops audio it has already decoded, so memory stays constant.
    for second in pcm.chunks(SAMPLE_RATE as usize) {
        let samples: Vec<f32> = second.iter().map(|&s| f32::from(s) / 32768.0).collect();
        transcription.push(&samples);
        transcription.by_ref().for_each(|words| append(&mut text, &words));
    }
    transcription.finish();
    transcription.for_each(|words| append(&mut text, &words));
    Ok(text.trim().to_string())
}

fn append(text: &mut String, words: &[Word]) {
    for word in words {
        if !word.join {
            text.push(' ');
        }
        text.push_str(&word.text);
    }
}

fn bytes(env: &mut Env, array: &JByteArray) -> Result<Vec<u8>> {
    Ok(env.convert_byte_array(array)?)
}

/// Returns a `Models` pointer that `free` must release.
#[unsafe(no_mangle)]
pub extern "system" fn Java_com_example_crackmyspeechup_NativeAsr_load<'a>(
    mut env: EnvUnowned<'a>, _this: JObject<'a>, asr: JByteArray<'a>, vad: JByteArray<'a>,
) -> jlong {
    env.with_env(|env| -> Result<jlong> {
        let (asr, vad) = (bytes(env, &asr)?, bytes(env, &vad)?);
        let models = Models::load(Files { asr: &asr, vad: &vad }).map_err(|e| BridgeError(e.into()))?;
        Ok(Box::into_raw(Box::new(models)) as jlong)
    })
    .resolve::<ThrowRuntimeExAndDefault>()
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_example_crackmyspeechup_NativeAsr_transcribe<'a>(
    mut env: EnvUnowned<'a>, _this: JObject<'a>, handle: jlong, pcm: JShortArray<'a>, lang: JString<'a>,
) -> JString<'a> {
    env.with_env(|env| -> Result<JString<'a>> {
        let mut samples = vec![0i16; pcm.len(env)?];
        pcm.get_region(env, 0, &mut samples)?;
        let lang = lang.try_to_string(env)?;
        // SAFETY: Recognizer passes only a handle from `load` that it has not freed, always from the same thread.
        let models = unsafe { &*(handle as *const Models) };
        let text = transcribe(models, &samples, &lang).map_err(BridgeError)?;
        Ok(JString::new(env, text)?)
    })
    .resolve::<ThrowRuntimeExAndDefault>()
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_example_crackmyspeechup_NativeAsr_free<'a>(
    _env: EnvUnowned<'a>, _this: JObject<'a>, handle: jlong,
) {
    // SAFETY: Recognizer calls this once per handle from `load`.
    drop(unsafe { Box::from_raw(handle as *mut Models) });
}

#[cfg(test)]
mod tests {
    use super::transcribe;
    use tinyasr::{Files, Models};

    fn read(path: &str) -> Vec<u8> {
        let path = format!("{}/../app/src/{path}", env!("CARGO_MANIFEST_DIR"));
        std::fs::read(&path).unwrap_or_else(|e| panic!("{path}: {e}. Run scripts/fetch-tinyasr.sh"))
    }

    fn models() -> Models {
        let (asr, vad) = (read("main/assets/en-ru-uk.tzf"), read("main/assets/silero_vad.onnx"));
        Models::load(Files { asr: &asr, vad: &vad }).unwrap()
    }

    fn wav(name: &str) -> Vec<i16> {
        let bytes = read(&format!("androidTest/assets/{name}"));
        let data = bytes.windows(4).position(|w| w == b"data").unwrap() + 8;
        bytes[data..].chunks_exact(2).map(|b| i16::from_le_bytes([b[0], b[1]])).collect()
    }

    #[test]
    fn recognizes_russian() {
        let text = transcribe(&models(), &wav("ru.wav"), "ru").unwrap().to_lowercase();
        assert!(text.contains("встречу") && text.contains("пятницу"), "{text}");
    }

    #[test]
    fn silence_and_empty_give_empty_text() {
        let models = models();
        for pcm in [&[0i16; 16_000][..], &[], &[0; 10]] {
            assert_eq!(transcribe(&models, pcm, "ru").unwrap(), "");
        }
    }

    #[test]
    fn unknown_language_is_an_error() {
        assert!(transcribe(&models(), &[], "de").is_err());
    }
}
