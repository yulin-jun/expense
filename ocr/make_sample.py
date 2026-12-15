"""
生成一张仿真的增值税电子普通发票样张，用于验证 OCR 流水线。
仅用于本地测试，非真实票据。

用法: .venv\\Scripts\\python.exe make_sample.py
输出: samples/sample_invoice.png
"""

import os
import sys

from PIL import Image, ImageDraw, ImageFont

W, H = 1240, 780
FONT_CANDIDATES = [
    r"C:\Windows\Fonts\msyh.ttc",
    r"C:\Windows\Fonts\simhei.ttf",
    r"C:\Windows\Fonts\simsun.ttc",
]


def load_font(size: int):
    for path in FONT_CANDIDATES:
        if os.path.exists(path):
            return ImageFont.truetype(path, size)
    return ImageFont.load_default()


def build(path: str) -> str:
    os.makedirs(os.path.dirname(path), exist_ok=True)
    img = Image.new("RGB", (W, H), "white")
    d = ImageDraw.Draw(img)

    title = load_font(34)
    f20 = load_font(20)
    f18 = load_font(18)
    f16 = load_font(16)

    d.rectangle([20, 20, W - 20, H - 20], outline="#8B1A1A", width=3)
    d.text((W // 2 - 150, 45), "电子发票（普通发票）", font=title, fill="#8B1A1A")

    d.text((45, 110), "发票号码：25312000000012345678", font=f20, fill="black")
    d.text((45, 145), "开票日期：2026年12月01日", font=f20, fill="black")
    d.text((45, 180), "发票代码：011002600111", font=f20, fill="black")

    d.line([40, 220, W - 40, 220], fill="#8B1A1A", width=2)

    rows = [
        ("购买方", "名称：北京云帆科技有限公司", "纳税人识别号：91110108MA01ABCDEF"),
        ("销售方", "名称：上海迅捷商旅服务有限公司", "纳税人识别号：91310115MA1K9XYZ12"),
    ]
    y = 240
    for tag, l1, l2 in rows:
        d.text((45, y), tag, font=f18, fill="black")
        d.text((180, y), l1, font=f16, fill="black")
        d.text((180, y + 30), l2, font=f16, fill="black")
        y += 70

    d.line([40, 395, W - 40, 395], fill="#8B1A1A", width=2)

    d.text((45, 415), "项目名称", font=f18, fill="black")
    d.text((420, 415), "数量", font=f18, fill="black")
    d.text((560, 415), "单价", font=f18, fill="black")
    d.text((760, 415), "金额", font=f18, fill="black")
    d.text((960, 415), "税率", font=f18, fill="black")

    items = [
        ("住宿服务", "2", "450.00", "900.00", "6%"),
        ("城市间交通费", "1", "620.00", "620.00", "9%"),
        ("餐饮服务", "3", "120.00", "360.00", "6%"),
    ]
    y = 455
    for it in items:
        d.text((45, y), it[0], font=f16, fill="black")
        d.text((430, y), it[1], font=f16, fill="black")
        d.text((560, y), it[2], font=f16, fill="black")
        d.text((760, y), it[3], font=f16, fill="black")
        d.text((960, y), it[4], font=f16, fill="black")
        y += 34

    d.line([40, 585, W - 40, 585], fill="#8B1A1A", width=2)
    d.text((45, 605), "合计金额：1880.00", font=f20, fill="black")
    d.text((420, 605), "合计税额：132.80", font=f20, fill="black")
    d.text((800, 605), "价税合计（大写）：贰仟零壹拾贰元捌角整", font=f16, fill="black")
    d.text((45, 645), "价税合计（小写）：¥2012.80", font=f20, fill="#8B1A1A")

    d.line([40, 690, W - 40, 690], fill="#8B1A1A", width=2)
    d.text((45, 705), "备注：本次报销共 3 张票据，申请人：李明，部门：市场部", font=f16, fill="black")
    d.text((880, 735), "开票人：系统自动开具", font=f16, fill="black")

    img.save(path)
    return path


if __name__ == "__main__":
    out = os.path.join(os.path.dirname(__file__), "samples", "sample_invoice.png")
    print(build(out))
