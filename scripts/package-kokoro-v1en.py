#!/usr/bin/env python3
"""Build the "more voices" Kokoro pack (kokoro-v1en): Kokoro v1.0 weights, its English voices, our CMUdict lexicon.

Same allowlist approach as package-kokoro-cmu-test.py: only the model, voice table, tokens and licence are read
from the pinned upstream archive; the lexicon is the reviewed CMUdict conversion (pass the file built by
scripts/neural-tts/build-lexicon-cmudict.py or taken from an installed kokoro-cmu-v1 pack; its hash is checked).
"""
import argparse
import hashlib
import json
import shutil
import tarfile
import tempfile
import zipfile
from pathlib import Path

ARCHIVE_SHA256 = "72c347230107ef8a31098ec4d468a605244beef5f1ed00db97efa13518800653"
ARCHIVE_DIR = "kokoro-int8-multi-lang-v1_0/"
LEXICON_SHA256 = "3f9d023400a8b0c4730c095729363c9374c8e8efbf65ad62e2df67f0d18efb50"
ROOT = Path(__file__).resolve().parents[1]
PACK = "kokoro-v1en"


def digest(path):
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


def package(source, lexicon, output, manifest_output):
    if digest(source) != ARCHIVE_SHA256:
        raise ValueError("Kokoro archive does not match the official release digest")
    if digest(lexicon) != LEXICON_SHA256:
        raise ValueError("Lexicon differs from the reviewed CMUdict conversion")
    with tempfile.TemporaryDirectory(dir=output.parent) as temporary:
        stage = Path(temporary)
        with tarfile.open(source, "r:bz2") as archive:
            for name in ("model.int8.onnx", "voices.bin", "tokens.txt", "LICENSE"):
                member = archive.getmember(ARCHIVE_DIR + name)
                if not member.isfile() or member.size <= 0:
                    raise ValueError("Expected regular model file: " + name)
                with archive.extractfile(member) as incoming, (stage / name).open("wb") as target:
                    shutil.copyfileobj(incoming, target)
        shutil.copyfile(lexicon, stage / "lexicon-us-en.txt")
        vocabulary = {line.split()[0] for line in (stage / "tokens.txt").read_text(encoding="utf-8").splitlines() if line.strip()}
        symbols = {p for line in (stage / "lexicon-us-en.txt").read_text(encoding="utf-8").splitlines() for p in line.split()[1:]}
        if not symbols <= vocabulary:
            raise ValueError("Lexicon symbols are absent from this model: " + repr(symbols - vocabulary))
        if (stage / "voices.bin").stat().st_size != 54 * 510 * 256 * 4:
            raise ValueError("Unexpected voice table size")
        for source_name, name in (("cmudict-LICENSE.txt", "CMUDICT-LICENSE.txt"), ("cmudict-NOTICE.txt", "CMUDICT-NOTICE.txt")):
            shutil.copyfile(ROOT / "scripts/neural-tts/licenses" / source_name, stage / name)
        (stage / "NOTICE.txt").write_text(
            "Kokoro weights: hexgrad/Kokoro-82M v1.0, Apache-2.0; ONNX conversion by k2-fsa/sherpa-onnx.\n"
            "US English lexicon converted independently from pinned CMUdict, under its included licence.\n"
            "No upstream pronunciation dictionary, legacy phonemizer data or non-English lexicon included.\n"
            "Tsuzuki natural voice pack: more English voices (speakers 0-27). Optional download for the Tsuzuki app.\n",
            encoding="utf-8", newline="",
        )
        files = {p.name: {"size": p.stat().st_size, "sha256": digest(p)} for p in sorted(stage.iterdir())}
        manifest = {"schema": 1, "pack": PACK, "language": "en", "speakers": "0-27",
                    "archiveSha256": ARCHIVE_SHA256, "lexiconSha256": LEXICON_SHA256, "files": files}
        manifest_bytes = (json.dumps(manifest, indent=2, sort_keys=True) + "\n").encode("utf-8")
        manifest_output.parent.mkdir(parents=True, exist_ok=True)
        with output.open("xb") as stream:
            with zipfile.ZipFile(stream, "w", compression=zipfile.ZIP_DEFLATED) as archive:
                for path in sorted(stage.iterdir()):
                    info = zipfile.ZipInfo(PACK + "/" + path.name, date_time=(2026, 11, 29, 0, 0, 0))
                    info.compress_type = zipfile.ZIP_DEFLATED
                    archive.writestr(info, path.read_bytes())
                info = zipfile.ZipInfo(PACK + "/manifest.json", date_time=(2026, 11, 29, 0, 0, 0))
                info.compress_type = zipfile.ZIP_DEFLATED
                archive.writestr(info, manifest_bytes)
        manifest_output.write_bytes(manifest_bytes)
    print(json.dumps({"pack": str(output), "bytes": output.stat().st_size, "sha256": digest(output)}))


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("source", type=Path)
    parser.add_argument("lexicon", type=Path)
    parser.add_argument("output", type=Path)
    parser.add_argument("--manifest", type=Path, required=True)
    args = parser.parse_args()
    package(args.source, args.lexicon, args.output, args.manifest)
