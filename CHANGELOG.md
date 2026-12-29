# Changelog

## 0.9.0 - 2026-12-29

First release.

### Speech to text

- Record speech and get text on the phone, offline and without an API key. Spoken language: Russian or English.
- Cancel a recording without recognizing it.
- Edit the recognized text, or type your own.

### Correction and translation

- **Fix text** corrects the text with Claude. **To {language}** translates it. Nothing is sent until you press the button.
- Choose the language in the header or by swiping the bottom panel.
- Show the result full screen with a double tap, and change its size.

### Settings

- API key, stored encrypted. Only its last six characters are shown.
- Claude model, spoken language, output languages, and default translation.

### Known limitations

- 64-bit ARM phones only.
- Typed text is sent to Claude as if it were speech in the selected spoken language.
- Tablets and unfolded foldable phones may ignore the portrait lock.
