@echo off
chcp 65001 >nul
cd /d %~dp0

set OCR_MKLDNN=1
set OCR_TEXTLINE_ORIENTATION=1
set OCR_DET_SIDE_LEN=960

echo ============================================
echo  OCR 服务: http://127.0.0.1:8001
echo  健康检查: GET  /health
echo  图片上传: POST /ocr   (form-data, 字段名 file)
echo  本地路径: POST /ocr/path  (json: {"path":"D:\\tmp\\a.jpg"})
echo  按 Ctrl+C 停止服务
echo ============================================
.venv\Scripts\python.exe -m uvicorn ocr_server:app --host 127.0.0.1 --port 8001

pause
