#!/usr/bin/env python3
"""Generate the sample media set used to test both playback engines.

Usage: python tools/samples/make_samples.py [--out DIR] [--force]

Needs ffmpeg on PATH (a "full" build with libx264, libx265, libvpx, libsvtav1,
libtheora and libopus). Writes short synthetic clips, subtitle files in several
formats and encodings, and manifest.json describing what each file contains and
which engine should play it ("media3", "mpv" or "either").

Formats FFmpeg cannot write (PGS, VobSub, VC-1, RealVideo 4) are listed in the
manifest as "missing" and have to be added from downloaded samples.
"""

import argparse
import json
import shutil
import subprocess
import sys
from pathlib import Path

SECONDS = 6
VIDEO = f"testsrc2=size=640x360:rate=25:duration={SECONDS}"
TONE = f"sine=frequency=440:sample_rate=48000:duration={SECONDS}"
TONE2 = f"sine=frequency=660:sample_rate=48000:duration={SECONDS}"

# name, ffmpeg output options, description, expected engine
CLIPS = [
    ("h264_aac.mp4", ["-c:v", "libx264", "-pix_fmt", "yuv420p", "-c:a", "aac"], "H.264 8-bit + AAC in MP4", "media3"),
    ("h264_10bit_aac.mkv", ["-c:v", "libx264", "-pix_fmt", "yuv420p10le", "-c:a", "aac"], "H.264 High 10 + AAC in MKV", "media3"),
    ("hevc_aac.mkv", ["-c:v", "libx265", "-pix_fmt", "yuv420p", "-c:a", "aac"], "HEVC 8-bit + AAC in MKV", "media3"),
    ("hevc_10bit_eac3.mkv", ["-c:v", "libx265", "-pix_fmt", "yuv420p10le", "-c:a", "eac3"], "HEVC 10-bit + E-AC-3 in MKV", "media3"),
    ("vp9_opus.webm", ["-c:v", "libvpx-vp9", "-b:v", "500k", "-c:a", "libopus"], "VP9 + Opus in WebM", "media3"),
    ("av1_opus.mkv", ["-c:v", "libsvtav1", "-preset", "10", "-c:a", "libopus"], "AV1 + Opus in MKV", "media3"),
    ("h264_ac3.mkv", ["-c:v", "libx264", "-pix_fmt", "yuv420p", "-c:a", "ac3"], "H.264 + AC-3 in MKV", "media3"),
    ("h264_dts.mkv", ["-c:v", "libx264", "-pix_fmt", "yuv420p", "-c:a", "dca", "-strict", "-2"], "H.264 + DTS in MKV", "media3"),
    ("h264_truehd.mkv", ["-c:v", "libx264", "-pix_fmt", "yuv420p", "-c:a", "truehd", "-strict", "-2"], "H.264 + TrueHD in MKV", "media3"),
    ("h264_flac.mkv", ["-c:v", "libx264", "-pix_fmt", "yuv420p", "-c:a", "flac"], "H.264 + FLAC in MKV", "media3"),
    ("h264_aac.ts", ["-c:v", "libx264", "-pix_fmt", "yuv420p", "-c:a", "aac"], "H.264 + AAC in MPEG-TS", "media3"),
    ("h264_aac.flv", ["-c:v", "libx264", "-pix_fmt", "yuv420p", "-c:a", "aac"], "H.264 + AAC in FLV", "media3"),
    ("h264_aac.mov", ["-c:v", "libx264", "-pix_fmt", "yuv420p", "-c:a", "aac"], "H.264 + AAC in MOV", "media3"),
    ("h263_aac.3gp", ["-s", "352x288", "-c:v", "h263", "-c:a", "aac", "-ac", "1", "-ar", "16000"], "H.263 + AAC in 3GP", "media3"),
    ("mpeg2_mp2.mpg", ["-c:v", "mpeg2video", "-b:v", "2M", "-c:a", "mp2"], "MPEG-2 + MP2 in MPEG-PS", "either"),
    ("mpeg4asp_mp3.avi", ["-c:v", "mpeg4", "-vtag", "XVID", "-bf", "2", "-q:v", "4", "-c:a", "libmp3lame"], "MPEG-4 ASP (Xvid style) + MP3 in AVI", "either"),
    ("wmv2_wmav2.wmv", ["-c:v", "wmv2", "-b:v", "1M", "-c:a", "wmav2"], "WMV 8 + WMA 2 in ASF", "mpv"),
    ("rv20_ac3.rm", ["-s", "352x288", "-c:v", "rv20", "-c:a", "ac3"], "RealVideo 2 + AC-3 in RealMedia", "mpv"),
    ("theora_vorbis.ogv", ["-c:v", "libtheora", "-q:v", "6", "-c:a", "libvorbis"], "Theora + Vorbis in Ogg", "mpv"),
]

AUDIO_ONLY = [
    ("audio.mp3", ["-c:a", "libmp3lame"], "MP3"),
    ("audio.m4a", ["-c:a", "aac"], "AAC in M4A"),
    ("audio.flac", ["-c:a", "flac"], "FLAC"),
    ("audio.opus", ["-c:a", "libopus"], "Opus"),
    ("audio.wav", ["-c:a", "pcm_s16le"], "PCM WAV"),
]

# (start, end, text). Line 2 has Cyrillic and line 3 Arabic so encoding bugs show up.
CUES = [
    (0.5, 2.0, "First subtitle line"),
    (2.5, 4.0, "Вторая строка субтитров"),
    (4.5, 5.8, "سطر الترجمة الثالث"),
]

# Subtitle layout check: two-line cue, Hindi, a line long enough to wrap, and two cues
# shown at the same time. Used for the "lines run together" class of bugs.
LAYOUT_SECONDS = 30
LAYOUT_CUES = [
    (1.0, 6.0, "This cue has two lines.\nThe second line should sit below the first."),
    (7.0, 12.0, "हिंदी उपशीर्षक: यह एक परीक्षण पंक्ति है"),
    (13.0, 19.0, "This is a very long subtitle line that should wrap onto two lines on a phone screen without any overlap."),
    (20.0, 28.0, "First of two cues shown at the same time"),
    (21.0, 28.0, "Second cue, overlapping the first in time"),
]

MISSING = [
    ("pgs.sup", "PGS (Blu-ray bitmap) subtitles", "media3"),
    ("vobsub.sub/.idx", "VobSub (DVD bitmap) subtitles", "mpv"),
    ("vc1.wmv", "VC-1 (WMV 9) video", "mpv"),
    ("rv40.rmvb", "RealVideo 4 in RMVB", "mpv"),
]


def ts_srt(t):
    ms = round(t * 1000)
    return f"{ms // 3600000:02}:{ms // 60000 % 60:02}:{ms // 1000 % 60:02},{ms % 1000:03}"


def ts_vtt(t):
    return ts_srt(t).replace(",", ".")


def ts_ass(t):
    cs = round(t * 100)
    return f"{cs // 360000}:{cs // 6000 % 60:02}:{cs // 100 % 60:02}.{cs % 100:02}"


# Full V4+ field lists, as written by Aegisub and expected by every player (Media3's parser maps
# fields by these names, so shortened Format lines silently produce empty subtitles).
ASS_STYLE_FORMAT = ("Name, Fontname, Fontsize, PrimaryColour, SecondaryColour, OutlineColour, BackColour, "
                    "Bold, Italic, Underline, StrikeOut, ScaleX, ScaleY, Spacing, Angle, BorderStyle, "
                    "Outline, Shadow, Alignment, MarginL, MarginR, MarginV, Encoding")
ASS_EVENT_FORMAT = "Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text"


def ass_style(name, size, colour, bold, outline, alignment, margin_v):
    return (f"Style: {name},Arial,{size},{colour},&H000000FF,&H00000000,&H80000000,"
            f"{-1 if bold else 0},0,0,0,100,100,0,0,1,{outline},0,{alignment},10,10,{margin_v},1")


def ass_dialogue(start, end, style, text):
    return f"Dialogue: 0,{ts_ass(start)},{ts_ass(end)},{style},,0,0,0,,{text}"


def ass_script(width, height, styles, events):
    return (f"[Script Info]\nScriptType: v4.00+\nPlayResX: {width}\nPlayResY: {height}\n\n"
            f"[V4+ Styles]\nFormat: {ASS_STYLE_FORMAT}\n" + "\n".join(styles) + "\n\n"
            f"[Events]\nFormat: {ASS_EVENT_FORMAT}\n" + "\n".join(events) + "\n")


def write_subtitles(out):
    files = []
    srt = "".join(f"{i}\n{ts_srt(a)} --> {ts_srt(b)}\n{text}\n\n" for i, (a, b, text) in enumerate(CUES, 1))
    (out / "h264_aac.srt").write_text(srt, encoding="utf-8")
    files.append(("h264_aac.srt", "SRT, UTF-8, matching the MP4 by name"))
    for codepage in ("cp1251", "cp1256"):
        # Each legacy code page can only hold its own script, so keep the lines it can encode.
        text = "".join(
            f"{i}\n{ts_srt(a)} --> {ts_srt(b)}\n{line}\n\n"
            for i, (a, b, line) in enumerate(CUES, 1)
            if _encodable(line, codepage)
        )
        name = f"subs_{codepage}.srt"
        (out / name).write_bytes(text.encode(codepage))
        files.append((name, f"SRT in {codepage}"))
    vtt = "WEBVTT\n\n" + "".join(f"{ts_vtt(a)} --> {ts_vtt(b)}\n{text}\n\n" for a, b, text in CUES)
    (out / "subs.vtt").write_text(vtt, encoding="utf-8")
    files.append(("subs.vtt", "WebVTT"))
    events = [ass_dialogue(a, b, "Default", text) for a, b, text in CUES]
    events.append(ass_dialogue(0.5, 5.8, "Top", "{\\move(40,40,600,40)}Moving styled sign"))
    ass = ass_script(
        640, 360,
        [ass_style("Default", 28, "&H0000FFFF", bold=True, outline=2, alignment=2, margin_v=10),
         ass_style("Top", 22, "&H00FF00FF", bold=False, outline=2, alignment=8, margin_v=10)],
        events,
    )
    (out / "subs.ass").write_text(ass, encoding="utf-8")
    files.append(("subs.ass", "ASS with two styles and a \\move animation"))
    sami = "<SAMI><BODY>\n" + "".join(
        f"<SYNC Start={round(a * 1000)}><P Class=ENUSCC>{text}\n<SYNC Start={round(b * 1000)}><P Class=ENUSCC>&nbsp;\n"
        for a, b, text in CUES
    ) + "</BODY></SAMI>\n"
    (out / "subs.smi").write_text(sami, encoding="utf-8")
    files.append(("subs.smi", "SAMI"))
    microdvd = "".join(f"{{{round(a * 25)}}}{{{round(b * 25)}}}{text}\n" for a, b, text in CUES)
    (out / "subs_microdvd.sub").write_text(microdvd, encoding="utf-8")
    files.append(("subs_microdvd.sub", "MicroDVD (frame based, 25 fps)"))
    mpl2 = "".join(f"[{round(a * 10)}][{round(b * 10)}]{text}\n" for a, b, text in CUES)
    (out / "subs_mpl2.txt").write_text(mpl2, encoding="utf-8")
    files.append(("subs_mpl2.txt", "MPL2"))
    return files


def write_layout_set(out, base, force):
    """30 s clip with LAYOUT_CUES as a matching .srt, plus an MKV with the same cues embedded as SRT and ASS."""
    srt = "".join(f"{i}\n{ts_srt(a)} --> {ts_srt(b)}\n{text}\n\n" for i, (a, b, text) in enumerate(LAYOUT_CUES, 1))
    (out / "subtitle_layout.srt").write_text(srt, encoding="utf-8")
    ass = ass_script(
        1280, 720,
        [ass_style("Default", 48, "&H00FFFFFF", bold=False, outline=3, alignment=2, margin_v=40)],
        [ass_dialogue(a, b, "Default", text.replace("\n", "\\N")) for a, b, text in LAYOUT_CUES],
    )
    (out / "subtitle_layout.ass").write_text(ass, encoding="utf-8")
    video = f"testsrc2=size=1280x720:rate=25:duration={LAYOUT_SECONDS}"
    tone = f"sine=frequency=440:sample_rate=48000:duration={LAYOUT_SECONDS}"
    mp4 = out / "subtitle_layout.mp4"
    if force or not mp4.exists():
        run(base + ["-f", "lavfi", "-i", video, "-f", "lavfi", "-i", tone,
                    "-c:v", "libx264", "-pix_fmt", "yuv420p", "-c:a", "aac", str(mp4)])
    mkv = out / "subtitle_layout_embedded.mkv"
    if force or not mkv.exists():
        run(base + ["-i", str(mp4), "-i", str(out / "subtitle_layout.srt"), "-i", str(out / "subtitle_layout.ass"),
                    "-map", "0:v", "-map", "0:a", "-map", "1:s", "-map", "2:s",
                    "-c:v", "copy", "-c:a", "copy", "-c:s:0", "srt", "-c:s:1", "ass",
                    "-metadata:s:s:0", "title=SRT", "-metadata:s:s:1", "title=ASS", str(mkv)])
    # One track each, flagged default, so players select it without any taps (useful on devices
    # that block adb input, such as Xiaomi phones).
    singles = []
    for codec, source in (("srt", "subtitle_layout.srt"), ("ass", "subtitle_layout.ass")):
        single = out / f"subtitle_layout_{codec}.mkv"
        if force or not single.exists():
            run(base + ["-i", str(mp4), "-i", str(out / source), "-map", "0:v", "-map", "0:a", "-map", "1:s",
                        "-c:v", "copy", "-c:a", "copy", "-c:s", codec, "-disposition:s:0", "default", str(single)])
        singles.append({"file": single.name, "description": f"Layout cues as one default {codec.upper()} track", "expect": "media3"})
    return [
        {"file": mp4.name, "description": "30 s H.264 + AAC; subtitle_layout.srt loads next to it", "expect": "media3"},
        {"file": mkv.name, "description": "Same clip with the layout cues embedded as SRT and ASS tracks", "expect": "media3"},
    ] + singles


def _encodable(text, codepage):
    try:
        text.encode(codepage)
        return True
    except UnicodeEncodeError:
        return False


def run(cmd):
    result = subprocess.run(cmd, capture_output=True, text=True, encoding="utf-8", errors="replace")
    if result.returncode != 0:
        tail = result.stderr.strip().splitlines()[-3:]
        raise RuntimeError(" | ".join(tail))


def main():
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--out", default=str(Path(__file__).resolve().parents[2] / "build" / "samples"))
    parser.add_argument("--force", action="store_true", help="rebuild files that already exist")
    args = parser.parse_args()
    if not shutil.which("ffmpeg"):
        sys.exit("ffmpeg not found on PATH")
    out = Path(args.out)
    out.mkdir(parents=True, exist_ok=True)
    base = ["ffmpeg", "-hide_banner", "-loglevel", "error", "-y"]
    manifest = {"clips": [], "audio": [], "subtitles": [], "missing": [], "failed": []}

    for name, opts, desc, engine in CLIPS:
        target = out / name
        try:
            if args.force or not target.exists():
                run(base + ["-f", "lavfi", "-i", VIDEO, "-f", "lavfi", "-i", TONE] + opts + [str(target)])
            manifest["clips"].append({"file": name, "description": desc, "expect": engine})
            print(f"ok      {name}")
        except RuntimeError as error:
            manifest["failed"].append({"file": name, "error": str(error)})
            print(f"FAILED  {name}: {error}")

    tracks = out / "tracks_2audio_2subs.mkv"
    try:
        if args.force or not tracks.exists():
            write_subtitles(out)
            run(base + [
                "-f", "lavfi", "-i", VIDEO, "-f", "lavfi", "-i", TONE, "-f", "lavfi", "-i", TONE2,
                "-i", str(out / "h264_aac.srt"), "-i", str(out / "subs.ass"),
                # No -shortest: every input already ends after SECONDS, and -shortest stalls on subtitle streams.
                "-map", "0:v", "-map", "1:a", "-map", "2:a", "-map", "3:s", "-map", "4:s",
                "-c:v", "libx264", "-pix_fmt", "yuv420p", "-c:a", "aac", "-c:s:0", "srt", "-c:s:1", "ass",
                "-metadata:s:a:0", "language=eng", "-metadata:s:a:1", "language=hin",
                "-metadata:s:s:0", "language=eng", "-metadata:s:s:1", "language=rus",
                str(tracks),
            ])
        manifest["clips"].append({
            "file": tracks.name,
            "description": "H.264 + two AAC tracks (eng, hin) + embedded SRT and ASS",
            "expect": "media3",
        })
        print(f"ok      {tracks.name}")
    except RuntimeError as error:
        manifest["failed"].append({"file": tracks.name, "error": str(error)})
        print(f"FAILED  {tracks.name}: {error}")

    for name, opts, desc in AUDIO_ONLY:
        target = out / name
        try:
            if args.force or not target.exists():
                run(base + ["-f", "lavfi", "-i", TONE] + opts + [str(target)])
            manifest["audio"].append({"file": name, "description": desc, "expect": "media3"})
            print(f"ok      {name}")
        except RuntimeError as error:
            manifest["failed"].append({"file": name, "error": str(error)})
            print(f"FAILED  {name}: {error}")

    try:
        manifest["clips"] += write_layout_set(out, base, args.force)
        print("ok      subtitle_layout set")
    except RuntimeError as error:
        manifest["failed"].append({"file": "subtitle_layout set", "error": str(error)})
        print(f"FAILED  subtitle_layout set: {error}")

    manifest["subtitles"] = [{"file": f, "description": d} for f, d in write_subtitles(out)]
    manifest["subtitles"] += [
        {"file": "subtitle_layout.srt", "description": "Layout check cues (two lines, Hindi, wrapping, overlap)"},
        {"file": "subtitle_layout.ass", "description": "Same cues as ASS"},
    ]
    manifest["missing"] = [{"file": f, "description": d, "expect": e} for f, d, e in MISSING]
    (out / "manifest.json").write_text(json.dumps(manifest, indent=2, ensure_ascii=False), encoding="utf-8")
    print(f"\n{len(manifest['clips'])} clips, {len(manifest['audio'])} audio files, "
          f"{len(manifest['subtitles'])} subtitle files, {len(manifest['failed'])} failed -> {out}")
    return 1 if manifest["failed"] else 0


if __name__ == "__main__":
    sys.exit(main())
