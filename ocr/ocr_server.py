"""
OCR HTTP 服务（FastAPI）
------------------------------------------------------------------
把 PaddleOCR 暴露为本地接口，供 Spring Boot 后端通过 HTTP 调用。
相比子进程方式，HTTP 常驻可避免每次调用重复加载模型（省 2-5 秒）。

启动:
    .venv\\Scripts\\python.exe -m uvicorn ocr_server:app --host 127.0.0.1 --port 8001

接口:
    GET  /health                服务与模型状态
    POST /ocr                   上传图片文件（multipart/form-data，字段名 file）
    POST /ocr/path              传入本地绝对路径（前端已上传到服务器磁盘时使用）

示例:
    curl -X POST http://127.0.0.1:8001/ocr -F "file=@D:/tmp/invoice.jpg"
"""

from __future__ import annotations

import os
import tempfile
import time
from typing import Any, Dict

from fastapi import FastAPI, File, HTTPException, UploadFile
from pydantic import BaseModel

from ocr_engine import get_engine, recognize

app = FastAPI(title="Expense OCR Service", version="1.0")

_ALLOWED_EXT = {".jpg", ".jpeg", ".png", ".bmp", ".webp", ".tif", ".tiff", ".pdf"}


class PathRequest(BaseModel):
    path: str


@app.get("/health")
def health() -> Dict[str, Any]:
    """返回服务状态；首次调用会触发模型加载。"""
    started = time.time()
    get_engine()
    return {"ok": True, "engine": "PaddleOCR", "load_ms": int((time.time() - started) * 1000)}


@app.post("/ocr")
async def ocr_upload(file: UploadFile = File(...)) -> Dict[str, Any]:
    ext = os.path.splitext(file.filename or "")[1].lower()
    if ext not in _ALLOWED_EXT:
        raise HTTPException(status_code=400, detail=f"不支持的格式: {ext}")

    fd, tmp_path = tempfile.mkstemp(suffix=ext)
    os.close(fd)
    try:
        with open(tmp_path, "wb") as fp:
            fp.write(await file.read())
        result = recognize(tmp_path)
        result["file"] = file.filename
        return result
    finally:
        try:
            os.remove(tmp_path)
        except OSError:
            pass


@app.post("/ocr/path")
def ocr_path(req: PathRequest) -> Dict[str, Any]:
    if not os.path.isfile(req.path):
        raise HTTPException(status_code=400, detail=f"文件不存在: {req.path}")
    return recognize(req.path)
