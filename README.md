# JSPYT Studio 4.9.5 · 영어·한글 가사 쌍 붙여넣기

영어 한 줄, 한글 한 줄, 빈 줄 형식을 인식합니다. 줄마다 영어와 한글을 함께 적용하며 원래 자막 시간을 유지합니다. 연결이 불명확하면 기존 자막 시간에 연결하거나 선택 범위에서 시간을 나눠 배치하는 확인 화면을 엽니다. 시간 표시 가사가 없는 경우 음원 길이와 영어 단어 수를 기준으로 시간을 추정할 수 있습니다. 시작·끝 초를 지정하고 싱크를 확인하세요. 붙여넣기 직후에는 되돌리기를 사용할 수 있습니다.

4.9.5는 별도 앱으로 설치됩니다. 이전 앱의 SRT를 저장한 뒤 새 앱에서 음원·커버와 SRT를 불러오세요.

# JSPYT Studio 4.9.4 · Jogic 폰트와 자막 시간 편집

기기에서 TTF/OTF를 선택하면 미리보기와 MP4 자막에 적용됩니다. 폰트는 앱 내부에 복사되어 저장됩니다. 선택한 폰트에 한글 글리프가 없으면 기기 대체 폰트가 사용될 수 있습니다.

전체 싱크는 초 단위로 조절하고, 자막별 시간 버튼에서 재생 위치를 시작·끝으로 지정하거나 0.1초씩 조정합니다. 시간을 저장하고 이전 편집을 되돌릴 수 있습니다. 인접 자막과의 경계도 함께 조정됩니다.

4.9.4는 별도 앱으로 설치됩니다. 이전 앱은 삭제하지 마세요. SRT를 저장하고 새 앱에서 음원과 커버를 선택한 뒤 가져올 수 있습니다.

# JSPYT Studio 4.9.3 · 번역 연결 확인

원문 표기가 다르거나 일부 번역만 붙여넣으면 원문 유사도와 순서를 이용해 연결 후보를 표시합니다. 연결 번호, 시간, 원문과 번역을 확인하고 적용할 수 있습니다. 반복 가사는 연결 위치를 확인하세요. 미연결 번역과 기존 번역은 자동으로 덮어쓰지 않습니다.

4.9.3은 별도 앱으로 설치됩니다. 이전 앱을 삭제하지 마세요. 이전 앱에서 SRT를 저장하고 새 앱에서 음원과 커버를 선택한 뒤 SRT를 가져올 수 있습니다.

# JSPYT Studio 4.9.2 · 줄바꿈 번역 붙여넣기

영어와 한국어를 번갈아 적은 가사 또는 한글만 자막 순서대로 적은 내용을 붙여넣을 수 있습니다. 영어 원문은 시간 표시 자막과 대조하고, 추임새의 번역은 생략할 수 있습니다. 줄 수나 순서가 맞지 않으면 적용하지 않고 오류를 표시합니다. JSON도 지원합니다. API 키는 필요하지 않습니다.

4.9.2는 별도 앱으로 설치됩니다. 이전 앱을 삭제하지 마세요. 이전 앱에서 SRT를 저장한 뒤 새 앱에서 음원과 커버를 선택하고 SRT를 가져올 수 있습니다.

# JSPYT Studio 4.9.1 · 번역 붙여넣기 수정

4.9.1은 4.9와 별도 앱으로 설치됩니다. 기존 4.9를 삭제하지 마세요. 가사해석 작업을 옮기려면 4.9에서 SRT를 저장하고 4.9.1에서 음원과 커버를 선택한 뒤 SRT를 가져오세요. 마크다운에서 붙은 대괄호 이스케이프를 처리하고 오류를 입력창에 표시합니다.

# JSPYT Studio 4.9 · Jogic 가사해석

4.9는 기존 4.8과 별도 앱으로 설치됩니다. 기존 프로젝트는 4.8에서 ZIP 전체 백업 후 4.9에서 복원하세요. Android 업데이트에 사용할 서명 키는 GitHub Actions의 JSPYT_JKS 및 JSPYT_PASSWORD 비밀로 설정할 수 있습니다. 키가 없으면 빌드마다 새 키를 생성합니다.

홈의 **가사해석 자동 제작 열기**에서 음원 파일을 선택하세요. 곡 정보가 파일에 있으면 자동 검색을 시작합니다. 검색 결과에서 가사 버전과 커버를 확인하고, 필요하면 SRT/LRC 또는 이미지를 직접 가져오세요.

- LRCLIB의 시간 표시 가사를 음원 길이와 비교합니다. MusicBrainz와 Cover Art Archive에서 커버를 검색합니다. 검색 결과와 실제 음원이 다르면 싱크를 직접 조정하세요.
- 번역 요청문을 복사해 ChatGPT에서 번역한 JSON을 붙여넣을 수 있습니다. OpenAI API 키를 직접 입력하면 앱에서 번역할 수도 있습니다. API 사용료가 발생할 수 있으며 키는 저장하지 않습니다.
- 배경 확장, 자막 위치·크기·색상, 싱크 보정과 개별 자막 편집을 지원합니다. 720p/1080p MP4는 Movies/Jogic에 저장됩니다. SRT도 별도 저장할 수 있습니다.
- 오디오 최대 300MB·20분, 48kHz 이하 모노/스테레오를 지원합니다. 기기 코덱에 따라 출력이 달라질 수 있습니다. 영상은 AAC로 재인코딩합니다.
- 음원·가사·커버의 사용 권한을 확인하세요. 유튜브 음원 추출은 제공하지 않습니다.

# JSPYT Studio 4.8

AI 이미지·영상 생성 연동을 제거했습니다. 사진과 영상 파일 가져오기, 일반 자료 검색, 자막, 더빙, 음악, 편집 및 내보내기를 유지합니다. 기존 프로젝트에 들어 있는 사진과 영상은 그대로 복원할 수 있습니다.

기존 버전에서 프로젝트를 ZIP 전체 백업한 뒤 4.8에서 복원하세요. 패키지 이름은 `kr.jspyt.studio.clean48`이며 별도로 설치됩니다.

빌드에는 JDK 17, Android SDK 35, Build Tools 35.0.0이 필요합니다. `bash build.sh`로 빌드합니다.

---

# JSPYT Documentary Studio 2.0

Android 10+용 스마트폰 영상 제작 앱. 오프라인 네이티브 MP4 엔진을 유지하면서 미지각 다큐멘터리 및 다른 채널에 재사용할 편집 기능을 추가했습니다.

- 대본 붙여넣기 → 문장 분할, CHAPTER / # 제목 인식, 최대 400장면. 미지각 예제는 11개 챕터의 짧은 제작용 샘플이며 전체 20분 대본은 별도 가져오기.
- 장면별 사진·영상, 구간 자르기, 배경 이어 쓰기, 자막, 확대/위치. 자료 탭에서 필요한 이미지/영상, 출처/라이선스 기록 및 빈 배경 검색.
- 기본 한국어 오프라인 TTS, 직접 녹음, 외부 오디오 가져오기(기기 WebView가 지원하는 MP3/WAV/M4A, 장면당 120초), 배경음악(볼륨/반복 혼합).
- 720p/1080p, 가로 MP4 및 선택 장면 쇼츠 MP4. 기존 렌더러는 정지 장면 5fps, 영상 장면 20fps. 원본 영상 소리는 음소거. 움직이는 사진이나 전환효과 미지원.
- 예상 SRT, 출력 완료 시 실제 음성 길이 SRT, 대본·자료·출처 복사.
- JSON 자동저장 및 백업(최대 60MB). 신규 녹음/오디오는 앱 내부 파일 참조, 영상은 원본 참조이므로 다른 기기/재설치 시 다시 연결해야 합니다. 사용하지 않는 오디오는 앱 내부에 남습니다. 기존 Film 1.2와 별도 앱으로 설치됩니다. 긴 영상은 챕터별 720p 출력부터 시험하세요.

## GPT JSON 형식
title, brand, series, color, tint, italic, badge, audio, speed, pitch, scenes. 각 장면: type(6 다큐, 기존 0~5 호환), chapter, tag, caption(화면 자막), say(내레이션), seconds(최소 초), asset(필요 이미지/영상 프롬프트), source(출처/라이선스), short(쇼츠 포함), blank(검은 배경 허용). image에 JPEG data URL 또는 images 객체와 photo 키. 실제 기기 파일 ID를 가정하지 마세요.

Build: JDK17, Android SDK 35, Build Tools 35.0.0, bash build.sh. Actions APK 아티팩트. 서명 키 시크릿 JSPYT_JKS / JSPYT_PASSWORD가 없다면 빌드마다 테스트 서명이 변경될 수 있습니다. 개인 키는 커밋하지 마세요.

## 2.1 motion update
Legacy baseball/hip-hop samples and photo generator removed. Choose 15/20/30fps, documentary photo zoom and horizontal pan with fixed captions, fade-in or dissolve from the previous final frame (no overlap), and optional clip looping. Motion preview is approximate; transitions apply on export. Long renders may be slow. New separate doc21 package. JSON media references are still not portable.

### Audio tracks
Narration waveform, trim start/end and gain; global looping music plus per-scene looping music and one-shot sound effect with offset and independent volume. Output mixes tracks; preview listens to individual sources, not the full mix. On imported/recorded PCM audio, waveform displays sampled peak levels. Gain above 1 is applied at export, not MediaPlayer preview.

### Portable ZIP projects
Project tab → ZIP 전체 백업, home → ZIP 프로젝트 복원. Archives include JSON, embedded photos, all linked voice/BGM/SFX files, and linked video sources. Restore creates fresh IDs and a new project; existing projects are unchanged. Limits: 2GB total uncompressed, 1GB per video, 20MB per normalized audio file, 64MB JSON. Requires sufficient disk space and accessible source files. ZIP restore is only supported in 2.1 and later. JSON remains a lightweight backup option.

## 3.0 production workflow
- Production tab: readiness count, automatic motion/transition preset, whole project, chapter or selected scene range export (landscape/portrait). Chapters are separate MP4s, not automatically merged.
- Batch photos and videos: natural file-name sort, empty scenes, sequential replacement, or leading scene number (001.jpg, 002.mp4). Preview mapping and confirm replacements. Native video picker supports up to 100 files at once. Failed video files are skipped. Photos are compressed to 1600px longest edge in batch mode.
- Full narration: select a 16-bit PCM WAV, up to 30 min, 8–48kHz, preferably mono 16kHz. Split by script length (approximate) or matching-count SRT cue starts, quantized to 0.2s; first scene starts at 0. Continuous segments avoid automatic 0.25s padding. Each segment max 120s and 19MB. Existing narration/scene duration replaced only on successful split. Not speech recognition or automatic forced alignment. MP3/M4A still supported per scene, not whole narration.
- Upload tab: title, description, hashtags, thumbnail copy/prompt, deduplicated source notes, estimated chapters and text export. Actual chapter times and SRT export from MP4 completion. No automatic YouTube uploads or external AI API.
- 3.0 uses separate package doc30 so debug APKs do not overwrite 2.1. ZIP backup/restore transfers full projects. Long real-device export still needs testing; use 720p/15fps for first run.

- Visual groups: optional integer scene field `visualGroup` (1–400). Batch placement mode “자료 그룹 번호” assigns one numbered photo/video to every scene in its group; matching video scenes continue the source range where possible. A group list can be copied from the production tab. Projects without groups still use normal scene numbering.

## 3.1 playback and fonts
Immersive Android layout with system bars hidden and cutout/keyboard insets, dedicated preview fullscreen toggle, continuously updating playback position, pause/resume and timeline scrubbing including in-scene video and photo movement. Imported voice resumes at its trimmed time; TTS preview after seeking uses an estimated text position, not exact audio alignment. Custom TTF/OTF/WOFF/WOFF2 (up to 8 MiB) is loaded using FontFace, saved inside project JSON and ZIP, applied to canvas preview and export. Korean glyph coverage depends on font. 3.1 installs separately (doc31); export ZIP from 3.0 and restore in 3.1 before removing old app.

## 3.2 smooth video preview / 60fps
- Native MediaPlayer + TextureView plays original video while preview is running, with a transparent canvas caption/gradient overlay and crop controls. Paused scrubbing uses the previous frame extractor. Short clip repeat uses seeks (a small seam is possible); unsupported video falls back to frame preview. Native preview can be disabled in the project FPS settings. Motion preview and TTS timing remain estimated. No network or interpolation.
- 60fps H.264 export is available when the device advertises support for the selected size/rate. 60fps does not invent frames for 24/30fps source clips; render speed and codec compatibility depend on the device. 30fps is recommended for most documentaries. 3.2 installs separately (doc32); transfer current projects using ZIP backup/restore.

## 3.3 live preview controls
Preview quality is independent of MP4 output: low 640px long edge (360p landscape equivalent), balanced 960 (540p), high 1920 (1080p). The canvas and paused frame extraction follow the selected quality; the native TextureView rendering size is capped by quality and actual screen size. MediaPlayer still decodes the original source, not a low-resolution proxy, so heavy source codecs may still stutter. Native playback uses hardware acceleration where supported, muted source audio, live scene caption overlay and crop. A periodic timeline position sync corrects substantial drift (>450ms with cooldown); this is not frame-accurate audio synchronization. Follow scenes compute preview start from the preceding estimated scene durations. MP4 FPS and resolution are unaffected. 3.3 installs separately (doc33), transfer projects via ZIP.

## 3.4 background removal
Scene and Style tabs include explicit photo/video removal and clear current scene. Adjacent repeated photos or followed video clips can be removed together, as can a numbered visual group. Confirm removal before applying. Only background references are cleared; source files, captions, voice, chapter, and scene duration are preserved. Remaining followed clips are detached at their previously estimated source start when needed. Missing backgrounds must be replaced or explicitly marked blank before export. Separate doc34 package; use ZIP backup from earlier versions.

## 3.5 automatic scene-length video loops
New and legacy projects default to looping selected video segments to fill the scene, then cut at the scene boundary (including actual narration duration on export). Old `repeat:false` is migrated to auto unless the new explicit `loopMode:'hold'` is set. New single video imports use the complete original by default, preserving manual trim controls. Scene and Style tabs allow hold-last-frame instead; Production tab enables auto loops for every video. Native full-clip loops use MediaPlayer looping; trimmed segments seek back to their selected start, so a small preview seam is possible. Export uses modulo source time. Separate doc35 package, ZIP transfer from previous versions.

## 4.0 automatic media collection
Project JSON may contain remoteAssets: [{group:1,scene:0,kind:"photo"|"video",url:"https://...direct-media-file",page:"https://...license-source-page",credit:"author",license:"license",label:"description",illustration:false}]. scene (1-based) overrides group if specified. Import a full project or merge a separate {remoteAssets:[...]} JSON in Production. Review licenses and explicitly start collection; only empty documentary scenes are filled, existing assets and intentionally blank scenes are preserved. Direct HTTPS CDN allowlist, redirects revalidated, 15MB/photo and 100MB/video, 600MB per run, timeout/cancel and failure log. Photos resized to 1600px long edge, videos validated MP4 and stored locally. Successful assets persisted after each item. Metadata preserved in JSON/ZIP and credit copy; this is NOT a stock search engine, cannot verify licenses automatically, does not scrape or bypass download restrictions. User must supply curated URLs and review suitability. Offline after collection. New package auto40; back up previous projects first.

## 4.1 automatic discovery
All empty documentary scenes are included in the plan, grouped by visual group and search query. The EP001 project has 40 English topic hints built in; other projects use searchHints, scene.searchHint or asset/caption text. Existing media and intentional blank scenes are preserved. Direct links first, then documented Commons/Openverse search; NASA for space topics. Optional user-supplied Pexels/Pixabay keys stored in local app preferences, never project backups. Candidate downloads retry with photos as fallback; CC BY/CC0/public-domain metadata preferred, other stock/NASA use conditions must be reviewed. All automatically placed materials flagged for review; fictional scenes use illustrative real media and credit marker, not generated documentary evidence. Optional locally generated explainer cards cover missing media but are not real stock footage. Download limit 600MB per run. Search heuristics are not semantic AI or guaranteed relevant; review results. New auto41 package; restore ZIP from 4.0.

4.1 follow-up: retry shortened queries when candidate downloads fail; show an illustrative-media label on hypothetical scene overlays, track generated cards separately from external media, reset attribution when manually replacing backgrounds, and test coverage of all 40 EP001 groups. Source relevance and licensing still require human review.

## 4.2 Supertonic 3 local narration
Uses ONNX Runtime Android 1.23.1, pinned archived Supertonic 3 weights (aafc6e32416a594460b32413efc49d7fe4ce6d46), downloaded to private storage by explicit user action. Four ONNX sessions, Korean text normalization, M1–M5/F1–F5, 4/8/12 denoising steps, speed and end pause, scene WAV generation. Default M2. Scene or missing/all synthesis, progress/cancel, save each successful scene, actual PCM length rounded to 0.2-second output ticks. Existing narration preserved by missing-only. Supertonic mode blocks export if a voiced scene has not been generated, avoiding silent substitution of default TTS. Models ~400MB, network for initial download or new voice style only, no paid service. ONNX runtime native libs arm64 and x86_64. Model is OpenRAIL-M; inference adapted from MIT Java reference (license in assets). Actual device speech quality and model download require testing, CI checks UI, timing and chunking without downloading weights. New package auto42; restore ZIP from 4.1; local model and stock API keys are not in ZIP.


## 4.3 문장 분리와 더빙 길이 맞춤

- 대본 가져오기는 마침표, 물음표, 느낌표와 줄바꿈에서 문장을 나눕니다. 소수점은 유지하며 긴 문장을 임의로 65자씩 자르지 않습니다.
- 더빙 또는 제작·출력 탭에서 **마침표마다 장면 나누기 · 복사본 만들기**를 누르면 기존 다큐 장면을 나눕니다. 사진과 영상은 유지합니다. 자막과 읽을 문장의 문장 수가 다르거나 WAV를 읽지 못한 장면은 유지합니다. 연결된 음성은 글자 길이와 주변의 조용한 구간으로 경계를 추정하므로 확인이 필요합니다.
- 기본으로 음성 길이에 맞춰 장면을 자릅니다. 출력 길이는 다음 영상 프레임 경계까지 올림하며 추가되는 시간은 최대 한 프레임입니다. 이어진 배경 영상은 이전 위치에서 계속 재생합니다. 최소 표시 시간을 쓰려면 자동 자르기를 끄세요.
- Supertonic 새 생성 시 자동 자르기가 켜져 있으면 마지막에 인위적인 여백을 더하지 않습니다. 기존 음성 파일의 원래 무음은 유지합니다.
- 4.3은 별도 앱입니다. 4.2에서 ZIP 전체 백업 후 4.3 홈에서 ZIP 프로젝트 복원으로 작업을 옮기세요.


## 4.4 화면 자막 줄바꿈

- 자막 입력창에서 누른 엔터를 미리보기와 MP4 화면에 그대로 반영합니다. 줄이 길면 화면 폭에 맞게 추가로 줄을 나눕니다.
- 엔터가 없는 자막은 기본으로 문장마다 줄을 바꿉니다. 스타일 탭에서 자동 줄바꿈을 끌 수 있습니다. 자막은 같은 장면에 함께 표시됩니다.
- SRT에도 같은 줄바꿈을 적용합니다. 4.4는 별도 앱이므로 기존 앱에서 ZIP 전체 백업 후 복원하세요.

## 4.5 음악 재생 및 내보내기 개선

- 전체 음악, 장면 배경음악, 효과음을 재생 미리보기에서 들을 수 있습니다. 탐색 후 재생하면 해당 위치에 맞춥니다. 음악 볼륨은 음악 탭에서 조절하세요.
- 음악과 효과음은 Android 파일 선택기로 가져와 스트리밍 변환합니다. 기존 300초 제한을 없앴습니다. WAV 형식의 파일 크기와 기기 저장 공간에 따른 한도는 남습니다. 오디오는 24kHz 모노 PCM으로 저장합니다.
- 빠른 출력에서 720p·15fps를 선택할 수 있습니다. 움직임의 부드러움은 줄어듭니다.
- 출력 음악은 파일을 조금씩 읽어 혼합합니다. 영상 배경은 지원되는 기기에서 순차 디코딩하고, 지원되지 않으면 기존 방식으로 처리합니다. 픽셀 변환과 인코더 입력도 개선했습니다. 실제 속도는 기기와 영상에 따라 달라집니다.
- 4.5는 별도 앱입니다. 기존 4.4에서 ZIP 전체 백업 후 4.5에서 복원하세요. ZIP 전체 용량 한도는 2GB입니다.

## Jogic 4.9.8 video background
In Jogic 가사해석 → 앨범 커버 / 배경 영상, choose a video from the device or switch between a saved cover and video. Video sound is muted. The song determines the output length, and short backgrounds repeat automatically from the beginning. Longer backgrounds are cut at the song end. Choose center crop or fit with black bars. MP4/H.264 is recommended for compatibility. Imported background videos can be up to 1 GB and are copied into app storage. Export speed depends on the device and source codec. This build installs separately as clean498.

## Jogic 4.9.8 inline lyric paste
The paste dialog accepts English and Korean on the same line or on separate lines, with optional blank lines. The importer splits mixed lines before matching existing timed cues. Repeated lines and English-only adlibs are retained. When timings differ, review the proposed range before applying. This build installs separately as clean498.

## Jogic 4.9.8 animated GIF covers
Choose a GIF with the cover image picker. GIF frames play against the song clock in preview and are composited into the exported MP4, repeating until the song ends. The cover crop, fit and soft expansion settings also apply to GIFs. Static covers and background videos remain selectable. GIF files are limited to 50 MB, 4096 pixels per side, 8.4 megapixels and 2000 frames. This build installs separately as clean498.

## Jogic 4.9.9 preview and export sync

Preview and MP4 now use the same native compositor, video frame selection and
output frame grid. The audio is converted on import to a shared PCM WAV timeline,
preserving its sample rate and mono/stereo channels. Playback waits for seeks
to complete and follows the media clock. Existing audio is prepared on first
open. Preview rendering may skip frames on slower devices to stay on the audio
clock. MP4 export uses the selected 15, 24 or 30 fps grid. This build installs
separately as clean499, so projects in previous app packages remain there.

AAC export measures encoder priming on the device and writes an MP4 audio edit
list to remove the measured delay while preserving the decoder preroll.

## Jogic 4.9.10 manual lyrics

Select an audio file, seek to a position and choose manual entry. Add English
and Korean text with start and end times, or capture the current playback
position. Multiple lines can be pasted and timed by tapping their starts and
ends during playback. Existing cues can be edited, deleted and restored.
Overlapping cues require confirmation before replacement. SRT/LRC import
remains available. This build installs separately as clean4910.

## Jogic 4.9.11 easy lyric entry

Use **가사 한 번에 넣기** after selecting audio. Paste from the clipboard or
type English and Korean on the same line or on successive lines. Blank lines
are optional. No SRT/LRC or API key is required.

The automatic button reuses existing cue times when possible. Equal line
counts reuse times in order; otherwise all pasted English lines must match
existing lines in order. Without matching times it estimates a proportional
timeline over the audio. This estimate does not recognize vocals and can
drift during instrumental passages. Optionally set the start/end range.
For precise timing, play the audio and tap once at each line's start, then
tap to finish the last line. Each next start ends the previous line.
Replacing existing lyrics asks for confirmation, and direct edits can be
undone. The older detailed editor remains under **직접 편집**.
This build installs separately as clean4911.

## Jogic 4.9.12 automatic lyric timing

After choosing the audio, copy the lyrics and tap **클립보드 가사 자동 넣기**.
The main button reads the clipboard only when tapped. Alternatively use
**가사 자동 싱크** to paste or type in the dialog. No timestamps, SRT/LRC,
API key or per-line tapping are required.

The editor first tries to align the pasted lines with the current timed
subtitles. If needed, it searches LRCLIB using the artist and title (or the
audio filename). Only that metadata is sent to the service. Candidate
recordings are checked against the duration and English words. Korean-only
input can use the existing order when the line counts agree, or a closely
matching title, artist and duration for online results.

When no suitable timed reference is available, the editor estimates timings
from the audio level and line lengths. This does not recognize singing and can
drift during instrumental sections. A persistent notice identifies the
estimate. Preview the result and use **방금 변경 되돌리기** if needed.
Detailed timing controls remain under **추가 기능 · 직접 편집**.
This build installs separately as clean4912.

## Jogic 4.9.13 가사 검색과 간편 적용

- 음원을 선택한 뒤 **이 곡 가사 자동 찾기**를 누르면 LRCLIB, NetEase,
  QQ Music, KuGou, Megalobiz, Internet Archive에서 시간 표시 가사를 찾습니다.
  검색에는 곡 제목과 아티스트만 전송합니다. 음원 파일은 전송하지 않습니다.
- 검색처를 동시에 조회하고 같은 시간과 가사는 묶어 표시합니다. 곡 정보와
  길이가 맞고 기존 자막이 없으면 자동 적용합니다. 다른 버전은 미리 본 뒤
  누르면 적용됩니다. **방금 변경 되돌리기**로 이전 자막을 복원할 수 있습니다.
- 클립보드의 영어와 한국어 가사를 넣는 자동 싱크도 같은 검색을 사용합니다.
  적절한 시간 표시 가사가 없으면 기존처럼 시간을 추정하며, 이 경우 미리보기
  확인이 필요합니다.
- Internet Archive는 공개된 항목의 SRT/LRC 파일을 검색합니다. Google,
  Bing, DuckDuckGo 웹 검색과 기기의 자막 파일 가져오기도 지원합니다.
- OpenSubtitles는 선택 기능입니다. 개인 API 키를 입력해 영어·한국어 영상
  자막을 찾을 수 있습니다. 다운로드 요청은 서비스 이용 횟수에 포함될 수
  있습니다. 키는 저장하지 않습니다. 영상 자막의 시간은 음원과 다를 수 있습니다.
- LRCLIB 외 일부 가사 검색처는 공개 웹 응답 형식에 의존합니다. 지역, 연결
  상태, 서비스 변경에 따라 결과가 없거나 연결에 실패할 수 있습니다.
  검색된 가사의 사용 권한은 별도로 확인하세요.

이 빌드는 clean4913으로 별도 설치됩니다.

## Jogic 4.9.14 음원 인식 싱크

- 기존 SRT/LRC 검색과 클립보드 자동 싱크를 유지합니다. 검색에서 맞는 시간을
  찾지 못하면 영어 원문을 음원에서 인식한 단어 시간과 대조할 수 있습니다.
- **음원 듣고 자동 싱크**에서 클립보드 가사, 현재 가사 또는 음원만 사용할 수
  있습니다. 음원만 사용하면 영어 가사도 인식합니다. 가사가 맞는지 검토하고
  기존 번역 붙여넣기로 한글을 연결하세요.
- 첫 사용 시 Whisper 모델을 직접 다운로드해야 합니다. 영어 기본은 약 142 MiB,
  영어 정밀은 약 466 MiB, 다국어 기본은 약 142 MiB입니다. 모델은 저장 후
  기기에서 실행되며 음원은 인식 서버로 전송하지 않습니다. 모델 다운로드에
  데이터와 저장 공간이 필요합니다. 기기에 따라 분석에 몇 분 이상 걸리고
  정밀 모델은 메모리를 더 사용합니다.
- 앱은 24초 구간을 겹쳐 인식하고 단어 시간과 원문을 순서대로 연결합니다.
  인식 일치도가 낮으면 검토 화면을 보여 줍니다. 배경음과 빠른 랩, 겹친 보컬,
  반복 후렴은 오인식이나 시간 오차가 생길 수 있습니다. 미리보기와 시간 조절을
  확인하세요. 음량 기반 시간 추정도 선택할 수 있습니다.
- whisper.cpp v1.9.6 (MIT), 고정 커밋
  96ec4d9823e9d0211944172da35f9f29134af990을 NDK로 빌드합니다.
  모델은 ggerganov/whisper.cpp의 GGML 모델을 사용하며 공개된 SHA-1을
  검증한 뒤 저장합니다. 라이선스는 assets/whisper-cpp-LICENSE.txt를 참고하세요.
- APK는 clean4914로 별도 설치됩니다. 기존 앱의 내부 프로젝트는 자동 이전되지
  않습니다. 지원 ABI는 arm64-v8a와 x86_64입니다.

## Jogic 4.9.15

음원 선택 후 커버와 가사를 별도로 검색합니다. 빠른 검색은 일치하는 결과가
도착하면 끝나며 검색처를 기다리는 시간은 최대 4초입니다. 같은 곡의 요청은
2분간 공유합니다. 추가 후보는 SRT · LRC 전체 검색에서 찾을 수 있습니다.
복사한 가사와 시간 표시 자막을 한 버튼으로 입력하고 되돌릴 수 있습니다.
편집 화면은 실시간 처리 지연을 추정해 보정합니다. 최종 영상 확인에서는
완성된 MP4를 직접 재생하고 같은 파일을 저장합니다. clean4915 별도 설치입니다.
