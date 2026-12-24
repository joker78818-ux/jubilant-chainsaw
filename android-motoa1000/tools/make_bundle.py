#!/usr/bin/env python3
"""Prepare a Motorola A1000 device bundle for org.qembian.motoa1000.

Converts a Motorola A1000 firmware super file (.shx) using qembian's
eka1/tools/moto_shx.py into ROM.bin, flash.img (64 MB: CS0 + CS1), and args.txt.
"""
import argparse
import pathlib
import subprocess
import sys


def main() -> None:
    parser = argparse.ArgumentParser(description="Build Motorola A1000 Android bundle")
    parser.add_argument("shx", type=pathlib.Path, help="Path to A1000 .shx super file")
    parser.add_argument(
        "--qembian",
        type=pathlib.Path,
        default=pathlib.Path(__file__).resolve().parents[2] / "qembian_ref",
        help="Path to cloned qembian repository",
    )
    parser.add_argument(
        "--out",
        type=pathlib.Path,
        default=pathlib.Path(__file__).resolve().parents[1] / "build" / "bundle" / "motoa1000",
        help="Output bundle directory",
    )
    args = parser.parse_args()

    moto_shx = args.qembian / "eka1" / "tools" / "moto_shx.py"
    if not moto_shx.exists():
        sys.exit(f"error: {moto_shx} not found")
    if not args.shx.exists():
        sys.exit(f"error: {args.shx} not found")

    args.out.mkdir(parents=True, exist_ok=True)
    subprocess.run([sys.executable, "-I", str(moto_shx), str(args.shx), str(args.out)], check=True)

    args_txt = args.out / "args.txt"
    args_txt.write_text(
        "\n".join([
            "# QEMU arguments for Motorola A1000 (OMAP1510, UIQ 2.1, Symbian 7.0 EKA1)",
            "-M",
            "motoa1000",
            "-m",
            "32M",
            "-drive",
            "if=pflash,format=raw,file=flash.img",
            "-display",
            "none",
            "",
        ]),
        encoding="utf-8",
    )
    print(f"Bundle written to {args.out}")


if __name__ == "__main__":
    main()
