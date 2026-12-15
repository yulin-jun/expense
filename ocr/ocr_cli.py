"""
命令行识别入口
------------------------------------------------------------------
供 Spring Boot 后端以子进程方式调用（ProcessBuilder），也便于人工单测。

用法:
    .venv\\Scripts\\python.exe ocr_cli.py D:\\path\\invoice.jpg
    .venv\\Scripts\\python.exe ocr_cli.py invoice.jpg --out result.json

约定:
    - 成功: 标准输出为 UTF-8 编码的 JSON，退出码 0
    - 失败: 标准错误输出错误信息，退出码非 0
"""

import argparse
import json
import sys


def main() -> int:
    # Windows 控制台默认 GBK，强制 UTF-8 避免中文乱码
    try:
        sys.stdout.reconfigure(encoding="utf-8")
        sys.stderr.reconfigure(encoding="utf-8")
    except Exception:
        pass

    parser = argparse.ArgumentParser(description="PaddleOCR 单图识别")
    parser.add_argument("image", help="图片路径")
    parser.add_argument("--out", help="结果写入的文件路径（可选）")
    parser.add_argument("--no-box", action="store_true", help="输出中省略坐标信息")
    args = parser.parse_args()

    try:
        from ocr_engine import recognize

        result = recognize(args.image)
    except Exception as exc:
        print(f"OCR 识别失败: {exc}", file=sys.stderr)
        return 2

    if args.no_box:
        for line in result["lines"]:
            line.pop("box", None)

    payload = json.dumps(result, ensure_ascii=False, indent=2)
    if args.out:
        with open(args.out, "w", encoding="utf-8") as fp:
            fp.write(payload)
        print(json.dumps({"ok": True, "out": args.out, "count": result["count"]}, ensure_ascii=False))
    else:
        print(payload)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
