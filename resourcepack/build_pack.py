from pathlib import Path
import json
import zipfile

ROOT = Path(__file__).parent
PACK = ROOT / "pack"
OUT = ROOT / "VirtualWaypoints-Survival-Map.zip"

def main():
    meta = PACK / "pack.mcmeta"
    if not meta.exists():
        raise SystemExit("Missing pack/pack.mcmeta")
    with zipfile.ZipFile(OUT, "w", zipfile.ZIP_DEFLATED) as archive:
        for path in sorted(PACK.rglob("*")):
            if path.is_file():
                archive.write(path, path.relative_to(PACK).as_posix())
    print(OUT)
    print("sha1=" + __import__("hashlib").sha1(OUT.read_bytes()).hexdigest())

if __name__ == "__main__":
    main()
