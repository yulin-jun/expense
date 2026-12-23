"""
OCR 引擎封装（PaddleOCR）
------------------------------------------------------------------
用途：为本项目（企业费用报销审核系统）提供票据文字识别能力。

版本策略（重要）：
    本项目锁定 PaddleOCR 2.7.3 + PaddlePaddle 2.6.2（PP-OCRv4）。
    原因：PaddlePaddle 3.x 的 PIR 新执行器与 Windows CPU 的 oneDNN 存在算子兼容
    缺陷（ConvertPirAttribute2RuntimeAttribute not support），只能关闭 oneDNN，
    实测单张票据需 25-35 秒。2.6.2 的 oneDNN 路径成熟，同机实测 0.97 秒/张。
    代码仍保留 3.x 调用分支，便于日后升级时兼容。

输出结构：
    {"file": 文件名, "count": 行数, "text": 按行拼接全文,
     "lines": [{"text": 文本, "score": 置信度, "box": 四点坐标}]}
"""

from __future__ import annotations

import os
import tempfile
import threading
from typing import Any, Dict, List

_BASE_DIR = os.path.dirname(os.path.abspath(__file__))
_MODEL_ROOT = os.path.join(_BASE_DIR, "models")
# 2.x 的模型缓存目录（仅当显式传入 model_dir 时作为兜底）
os.environ.setdefault("PADDLE_HOME", _BASE_DIR)

_ENGINE = None
_LOCK = threading.Lock()


def _ocr_major_version() -> int:
    import paddleocr

    version = getattr(paddleocr, "__version__", "0")
    try:
        return int(str(version).split(".")[0])
    except ValueError:
        return 0


def _build_engine():
    from paddleocr import PaddleOCR

    use_mkldnn = os.getenv("OCR_MKLDNN", "1") == "1"
    use_angle_cls = os.getenv("OCR_TEXTLINE_ORIENTATION", "1") == "1"

    if _ocr_major_version() >= 3:
        return PaddleOCR(
            lang="ch",
            enable_mkldnn=use_mkldnn,
            use_doc_orientation_classify=os.getenv("OCR_DOC_ORIENTATION", "1") == "1",
            use_doc_unwarping=os.getenv("OCR_DOC_UNWARP", "0") == "1",
            use_textline_orientation=use_angle_cls,
        )

    # ---- PaddleOCR 2.x ----
    v2 = os.path.join(_MODEL_ROOT, "v2")
    kwargs: Dict[str, Any] = {
        "lang": "ch",
        "use_angle_cls": use_angle_cls,
        "enable_mkldnn": use_mkldnn,
        "show_log": False,
        "det_limit_side_len": int(os.getenv("OCR_DET_SIDE_LEN", "960")),
        "det_limit_type": "max",
    }
    # 模型放在项目内，避免依赖用户目录缓存
    det_dir = os.path.join(v2, "det", "ch", "ch_PP-OCRv4_det_infer")
    rec_dir = os.path.join(v2, "rec", "ch", "ch_PP-OCRv4_rec_infer")
    cls_dir = os.path.join(v2, "cls", "ch_ppocr_mobile_v2.0_cls_infer")
    if os.path.isdir(det_dir):
        kwargs["det_model_dir"] = det_dir
    if os.path.isdir(rec_dir):
        kwargs["rec_model_dir"] = rec_dir
    if os.path.isdir(cls_dir):
        kwargs["cls_model_dir"] = cls_dir
    return PaddleOCR(**kwargs)


def get_engine():
    """线程安全的懒加载，进程内只初始化一次。"""
    global _ENGINE
    if _ENGINE is None:
        with _LOCK:
            if _ENGINE is None:
                _ENGINE = _build_engine()
    return _ENGINE


def _to_plain(obj: Any) -> Any:
    """把 numpy 数组/元组递归转为可 JSON 序列化的原生类型。"""
    if hasattr(obj, "tolist"):
        return obj.tolist()
    if isinstance(obj, dict):
        return {k: _to_plain(v) for k, v in obj.items()}
    if isinstance(obj, (list, tuple)):
        return [_to_plain(v) for v in obj]
    return obj


def _from_v2(raw: Any) -> List[Dict[str, Any]]:
    """解析 2.x 返回：res = [[ [box, (text, score)], ... ]]。"""
    lines: List[Dict[str, Any]] = []
    pages = raw if isinstance(raw, list) else []
    for page in pages:
        if not page:
            continue
        for item in page:
            try:
                box, payload = item[0], item[1]
                text, score = payload[0], payload[1]
            except (IndexError, TypeError):
                continue
            if not text:
                continue
            lines.append(
                {
                    "text": str(text).strip(),
                    "score": round(float(score), 4),
                    "box": _to_plain(box),
                }
            )
    return lines


def _from_v3(raw: Any) -> List[Dict[str, Any]]:
    """解析 3.x 返回的对象列表（rec_texts / rec_scores / rec_polys）。"""
    lines: List[Dict[str, Any]] = []
    for item in raw or []:
        data: Dict[str, Any] = {}
        if isinstance(item, dict):
            data = item
        else:
            for attr in ("json", "res"):
                val = getattr(item, attr, None)
                if isinstance(val, dict):
                    data = val.get("res", val)
                    break
        texts = data.get("rec_texts") or []
        scores = data.get("rec_scores") or []
        polys = data.get("rec_polys")
        if polys is None:
            polys = data.get("dt_polys") or []
        for i, text in enumerate(texts):
            if not text:
                continue
            lines.append(
                {
                    "text": str(text).strip(),
                    "score": round(float(scores[i]), 4) if i < len(scores) else None,
                    "box": _to_plain(polys[i]) if i < len(polys) else None,
                }
            )
    return lines


def recognize(image_path: str) -> Dict[str, Any]:
    """识别单张图片或 PDF（逐页），返回结构化结果。"""
    if os.path.splitext(image_path)[1].lower() == ".pdf":
        return recognize_pdf(image_path)

    engine = get_engine()

    if _ocr_major_version() >= 3:
        raw = engine.predict(input=image_path)
        lines = _from_v3(raw)
    else:
        raw = engine.ocr(image_path, cls=True)
        lines = _from_v2(raw)

    return {
        "file": os.path.basename(image_path),
        "count": len(lines),
        "text": "\n".join(line["text"] for line in lines),
        "lines": lines,
    }


def _pdf_text_layer(pdf_path: str, dpi: int, max_pages: int) -> tuple:
    """
    读取 PDF 文本层（电子发票通常自带文本层，坐标精确、无识别错字）。
    返回 (lines, pages)；扫描件无文本层时 lines 为空。
    """
    import re

    import pymupdf

    zoom = dpi / 72.0
    doc = pymupdf.open(pdf_path)
    pages = min(doc.page_count, max_pages)
    lines: List[Dict[str, Any]] = []
    try:
        for page_no in range(pages):
            page = doc.load_page(page_no)
            data = page.get_text("dict")
            for block in data.get("blocks", []):
                if block.get("type") != 0:
                    continue
                for ln in block.get("lines", []):
                    for span in ln.get("spans", []):
                        text = span.get("text") or ""
                        x0, y0, x1, y1 = span.get("bbox", (0, 0, 0, 0))
                        if not text.strip() or x1 <= x0:
                            continue
                        # 同一 span 内可能并排多个单元格（如 "名称  规格型号  单位"），按空白拆块并按字符位置估算坐标
                        total = len(text)
                        width = x1 - x0
                        for m in re.finditer(r"\S+", text):
                            sx = x0 + width * m.start() / total
                            ex = x0 + width * m.end() / total
                            box = [
                                [sx * zoom, y0 * zoom],
                                [ex * zoom, y0 * zoom],
                                [ex * zoom, y1 * zoom],
                                [sx * zoom, y1 * zoom],
                            ]
                            lines.append(
                                {"text": m.group(0), "score": 1.0, "box": box, "page": page_no + 1}
                            )
    finally:
        doc.close()
    return lines, pages


def recognize_pdf(pdf_path: str, dpi: int = 200, max_pages: int = 3) -> Dict[str, Any]:
    """
    PDF 识别：优先使用文本层（电子发票），扫描件回退 PaddleOCR 逐页渲染识别。
    票据正文通常在第 1 页，默认最多取前 3 页，避免多页附件拖慢响应。
    """
    text_lines, pages = _pdf_text_layer(pdf_path, dpi, max_pages)
    chars = sum(len(line["text"]) for line in text_lines)
    if chars >= 30 and any("发票" in line["text"] for line in text_lines):
        return {
            "file": os.path.basename(pdf_path),
            "pages": pages,
            "count": len(text_lines),
            "text": "\n".join(line["text"] for line in text_lines),
            "lines": text_lines,
        }

    import pymupdf

    engine = get_engine()
    doc = pymupdf.open(pdf_path)
    zoom = dpi / 72.0

    all_lines: List[Dict[str, Any]] = []
    temp_files: List[str] = []
    try:
        for page_no in range(pages):
            page = doc.load_page(page_no)
            pix = page.get_pixmap(matrix=pymupdf.Matrix(zoom, zoom))
            fd, tmp_png = tempfile.mkstemp(suffix=".png")
            os.close(fd)
            temp_files.append(tmp_png)
            pix.save(tmp_png)

            if _ocr_major_version() >= 3:
                lines = _from_v3(engine.predict(input=tmp_png))
            else:
                lines = _from_v2(engine.ocr(tmp_png, cls=True))
            for line in lines:
                line["page"] = page_no + 1
            all_lines.extend(lines)
    finally:
        doc.close()
        for path in temp_files:
            try:
                os.remove(path)
            except OSError:
                pass

    return {
        "file": os.path.basename(pdf_path),
        "pages": pages,
        "count": len(all_lines),
        "text": "\n".join(line["text"] for line in all_lines),
        "lines": all_lines,
    }


if __name__ == "__main__":
    import json
    import sys

    if len(sys.argv) < 2:
        print("用法: python ocr_engine.py <图片路径>")
        raise SystemExit(1)
    print(json.dumps(recognize(sys.argv[1]), ensure_ascii=False, indent=2))
