# Long recording: find, isolate, enhance, transcribe

Use when a source is a many-hour recording (phone overnight capture, body recorder, dashcam) and the target is one known event inside it: a conversation, a meeting, a call. The goal is a clean two-file result — an exact slice of the original plus an enhanced listenable version — and a timestamped transcript.

Related: `audio_cleanup-workflow.md` (filter choices for dialogue), `audio_transcription-workflow.md` (model/venv details and the DeepFilterNet shim).

## 1. Inventory the source before anything else

```bash
ffprobe -hide_banner -i recording.wav          # duration, codec, rate, channels
ls -l recording.wav                            # confirm header offset for byte maths
```

* Check the *effective* bit depth, not just the container. An 8-bit 7350 Hz phone capture has a ±1 LSB floor in quiet stretches: those hours are not quiet rooms, they are destroyed audio. Say so in the result.
* Cheap global stats first: read the PCM in chunks and print per-minute RMS in LSB and peak. A mean of dB values hides the dynamic range; always look at percentiles too.

## 2. Map candidates, then confirm with speech

Level alone is not evidence. A steady loud stretch is usually an engine, a pocket or music; a cafe conversation is loud-ish but *modulated*.

1. Per-minute RMS + band ratio (speech lives in 700–3500 Hz; rumble and engines sit below 300 Hz) and spectral flatness.
2. A Silero VAD pass over the whole file with `faster_whisper.vad.get_speech_timestamps` (~2 min for 24 h). Treat it as a hint only — it fires on broadband noise.
3. Short ASR probes: 20–30 s clips every 1–10 min, `beam_size=1`, peak-normalise each clip, append one JSON line per probe and flush. This is the step that actually locates an event; "Thanks for watching!" / repeated short lines mark music or TV.
4. Refine with 20 s probes at 20–30 s spacing across the suspected boundaries. Look for physical markers: a PA announcement, an order at a counter, a greeting, a farewell.

Split the probe range across 3–6 parallel workers when the sweep is large.

## 3. Pick the clip and cut it exactly

* Prefer a boundary with a few seconds of margin around the event, and state both the chosen window and the actual event span in the reply.
* `ffmpeg -ss … -c copy` on WAV can land seconds off, and `-ss` with re-encode still shifts a few samples (resampler priming). For a bit-exact slice, read the byte range and rebuild the header:

```python
import struct
SR, start, dur = 7350, 49350, 4920
src = open("recording.wav", "rb"); src.seek(44 + start * SR)   # 44-byte canonical header
data = src.read(dur * SR)
hdr = (b"RIFF" + struct.pack("<I", 36 + len(data)) + b"WAVEfmt "
       + struct.pack("<IHHIIHH", 16, 1, 1, SR, SR, 1, 8) + b"data" + struct.pack("<I", len(data)))
open("raw.wav", "wb").write(hdr + data)
```

Verify by re-reading the same range from the source and asserting byte equality.

## 4. Enhance for listening, and prove it

Do not trust "sounds better" when you cannot listen. Measure: level of quiet frames versus speech frames in the raw and processed versions at matched loudness.

* Voice enhancement: DeepFilterNet3 with `atten_lim_db≈15`. Full suppression over-gates consonants and *lowers* ASR word counts.
* Then `highpass=f=85`, a small cut at 300 Hz, `+2.5 dB` at 2.5 kHz.
* Finish with constant gain plus `alimiter`. Dynamic `loudnorm` and compression re-raise the noise floor and cancel the denoising.
* Decide between candidate chains by transcribing the same 60–90 s with the final ASR model and comparing word counts, `avg_logprob` and the measured floor drop. Keep the chain that wins on both.
* Ship 16 kHz mono s16 for band-limited sources (a 7.35 kHz source has no content above 3.7 kHz).

## 5. Transcribe in parallel

Use `BatchedInferencePipeline` over ~820 s chunks, one process per chunk. See `audio_transcription-workflow.md` for the model/venv setup, the `condition_on_previous_text=False` setting, and the fact that `large-v3` int8 can loop into repetition on 8-bit material while `medium.en` stays usable.

* Add each chunk's offset to segment and word times; merge, then drop overlaps.
* Save JSONL per chunk as it runs so an interrupted job still leaves work.

## 6. Format the transcript

* Split whisper's long segments at word gaps ≥ 0.7 s; fold fragments under four words into the previous line; collapse consecutive duplicate lines (a sign of music).
* Give two timestamps per line: clip-relative and wall clock (`clip start + offset`).
* Deliver `.txt` for reading, `.json` for querying, `.srt` for subtitles.
* State explicitly that there is no diarization unless one was run, and flag unreliable proper nouns instead of silently normalising them.

## 7. Deliver and record

* Outputs go to the user's target directory (for example `<source>/local.syncthing/`), named after the event: `<event>_raw.wav`, `<event>_enhanced.wav`, `<event>_transcript.{txt,json}`, `<event>.srt`.
* Delete the large intermediates (48 kHz work files, test clips) once the deliverables are verified; keep the venv and model cache for reuse.
* Write one task note in `context/` with source, boundaries, chain settings, measured effects, ASR settings and known errors. Put reusable method here, not in the task note.

## Long CPU-bound work: parallelise by default

Any job measured in minutes on this machine should be split across cores rather than run single-threaded:

* Chunk the input, run N independent worker processes (here: 6 × 5 threads on 32 cores), each writing its own JSONL/partial output, then merge.
* Prefer several medium-parallel workers over one heavily threaded job: 6 × 5 threads gave ~10x realtime where one 28-thread job gave ~2.7x.
* Avoid oversubscription — total threads ≈ core count; leave headroom for the OS and for other tools running alongside.
* Download models/weights once in a single process first; N processes starting together reset each other's partial cache.
* Keep the job attached to the turn or, for long runs, use a background task with a log file; never leave a long job without incremental output.
