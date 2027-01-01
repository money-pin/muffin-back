"""템플릿에 글자를 얹어 1080x1350 JPEG를 만든다. 좌표는 4320x5400 원본 기준."""
from itertools import combinations
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

A = Path(__file__).parent / "assets"
SECTORS = {
    "FINANCE": ("금융", "주가는"), "BIO": ("바이오", "주가는"), "CRYPTO": ("코인", "가격은"),
    "DEFENSE": ("방산", "주가는"), "AUTO": ("자동차", "주가는"), "TECH": ("테크", "주가는"),
    "BOND": ("채권", "가격은"), "USD": ("달러", "환율은"), "GOLD": ("금", "가격은"),
    "DEPOSIT": ("예금", "금리는"), "SEMICONDUCTOR": ("반도체", "주가는"), "ENERGY": ("에너지", "주가는"),
}
LEFT, MAX_WIDTH = 360, 3600
GRAY, DATE_GRAY, ORANGE = (98, 98, 98), (163, 160, 157), (244, 108, 14)


def font(weight, size):
    return ImageFont.truetype(str(A / "fonts" / f"Pretendard-{weight}.otf"), size)


def clean(text):
    return " ".join(text.replace("…", "⋯").split())


def wrap(text, f, width, max_lines):
    """줄 수가 가장 적고 길이가 고르게 나눈다. max_lines 안에 안 들어가면 None."""
    words = text.split()
    for count in range(1, min(max_lines, len(words)) + 1):
        options = []
        for cuts in combinations(range(1, len(words)), count - 1):
            edges = (0, *cuts, len(words))
            lines = [" ".join(words[i:j]) for i, j in zip(edges, edges[1:])]
            if max(map(f.getlength, lines)) <= width:
                options.append(lines)
        if options:
            return min(options, key=lambda o: max(map(f.getlength, o)))
    return None


def fit(text, size, width=MAX_WIDTH):
    """최대 3줄에 들어갈 때까지 글자를 줄인다."""
    for s in range(size, 159, -8):
        f = font("Bold", s)
        if lines := wrap(text, f, width, 3):
            return lines, f
    raise ValueError(f"제목이 너무 깁니다: {text}")


def fill(text, f, width, max_lines):
    """본문용: 앞 줄부터 채우고, 넘치면 마지막 줄을 말줄임한다."""
    lines = []
    for word in text.split():
        if lines and f.getlength(f"{lines[-1]} {word}") <= width:
            lines[-1] += f" {word}"
        else:
            lines.append(word)
    if len(lines) > max_lines:
        lines = lines[:max_lines]
        lines[-1] += "⋯"
    return [ellipsize(line, f, width) for line in lines]


def ellipsize(line, f, width):
    if f.getlength(line) <= width:
        return line
    while line and f.getlength(line + "⋯") > width:
        line = line[:-1]
    return line.rstrip() + "⋯"


def put(draw, x, top, text, f, color="black"):
    """top은 글자(한글)의 실제 윗선이다. Figma에서 잰 좌표를 그대로 쓴다."""
    draw.text((x, top - f.getbbox("가")[1]), text, font=f, fill=color)


def save(image, path):
    image.resize((1080, 1350), Image.LANCZOS).save(path, quality=95)


def briefing(day, headline, titles, path):
    image = Image.open(A / "briefing_bg.png").convert("RGB")
    image.paste(Image.open(A / "briefing_header.png"), (300, 820))
    draw = ImageDraw.Draw(image)
    small = font("Medium", 120)
    put(draw, 325, 339, f"{day:%Y.%m.%d}", small, DATE_GRAY)
    put(draw, 3922 - small.getlength("@muffin.ai.kr"), 339, "@muffin.ai.kr", small, DATE_GRAY)
    medium = font("Medium", 146)
    for i, text in enumerate(titles):
        put(draw, 330, 2943 + 284 * i, ellipsize(clean(text), medium, MAX_WIDTH), medium, GRAY)
    lines, f = fit(clean(headline), 252, 3650)
    for i, line in enumerate(lines):  # 마지막 줄 위치를 고정하고 위로 쌓는다
        put(draw, 325, 4511 - 372 * (len(lines) - 1 - i), line, f, ORANGE)
    save(image, path)


def news(title, summary, sector, path):
    image = Image.open(A / "news_bg.png").convert("RGB")
    draw = ImageDraw.Draw(image)
    lines, f = fit(clean(title).rstrip("."), 272)
    for i, line in enumerate(lines):
        put(draw, LEFT, 467 + 388 * i, line, f)
    medium = font("Medium", 122)
    top = 467 + 388 * len(lines) + 150
    for i, line in enumerate(fill(clean(summary), medium, 3400, 5)):
        put(draw, LEFT, top + 192 * i, line, medium, GRAY)

    if sector:
        sector_row(image, draw, sector)
    image.paste(Image.open(A / "buttons.png"), (1100, 4420))
    save(image, path)


def sector_row(image, draw, sector):
    name, suffix = SECTORS[sector]
    icon = Image.open(A / "icons" / f"{sector}.png").convert("RGBA")
    box = icon.getbbox()
    icon = icon.crop((box[0], 0, box[2], icon.height))
    label = font("Bold", 208)
    a, c = label.getlength(name), label.getlength(suffix)
    x = 2165 - (a + 16 + icon.width + 64 + c) / 2
    put(draw, x, 4140, name, label)
    image.paste(icon, (round(x + a + 16), 4124), icon)
    put(draw, x + a + 16 + icon.width + 64, 4140, suffix, label)


def outro(path):
    save(Image.open(A / "outro.png").convert("RGB"), path)
