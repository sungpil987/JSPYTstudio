# JSPYT Studio 4.7 · Nightmare 사진 연결

이 버전은 별도로 설치한 Nightmare Mobile의 로컬 API를 이용합니다. AI 모델 자체는 JSPYT에 포함되지 않습니다. 모델 설치, API 사용 조건 및 기기 호환성은 Nightmare에서 확인하세요.

## 사용법

1. [Nightmare APK](https://github.com/AbrahamPaulJ/nightmare-mobile/releases/latest)를 설치하고 이미지 모델을 내려받아 선택합니다.
2. Nightmare에서 Settings → Advanced → API → Listen on the local network를 켜고 표시된 토큰을 복사합니다. API는 LAN에도 열릴 수 있습니다.
3. JSPYT의 제작·출력 → 무료 사진 생성 · Nightmare 연결에서 토큰을 입력하고 연결 확인을 누릅니다.
4. 빈 장면 사진 일괄 생성·적용을 누르거나 장면 탭에서 설명을 편집하고 현재 장면 사진을 생성합니다.
5. 작업을 마치면 Nightmare의 API를 끕니다. 대기 중단 시 이미 시작한 Nightmare 작업은 계속될 수 있습니다.

토큰은 JSPYT 실행 중 메모리에만 보관하며 프로젝트에 저장하지 않습니다. JSPYT는 127.0.0.1:8820에만 요청합니다. 일괄 생성은 기존 배경을 유지하며, 저장 실패 시 해당 장면 변경을 되돌립니다. 현재 장면 생성은 확인 후 다큐 형식으로 바뀌고 기존 배경을 교체합니다. 대본과 더빙은 유지합니다. 사진은 JPEG로 저장되며 프로젝트의 기존 60MB 저장 한도가 적용됩니다.

Nightmare 소프트웨어는 CC BY-NC 4.0으로 배포됩니다. 상업적 이용과 생성 모델의 조건은 각각 확인하세요. 이 연결 기능이 상업적 이용 권한을 제공하지 않습니다.

## 빌드와 확인

JDK 17, Android SDK 35, Build Tools 35.0.0에서 `bash build.sh`로 빌드합니다. GitHub Actions의 Android APK 워크플로도 포함되어 있습니다. JS 테스트는 `node test/nightmare-images.test.js`로 실행합니다. 패키지 이름은 `kr.jspyt.studio.local47`로 별도 설치됩니다. 기존 프로젝트는 4.6에서 ZIP 백업 후 복원하세요. 실제 S25에서의 연결과 생성은 아직 검증하지 못했습니다.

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
