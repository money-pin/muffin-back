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
GRAY, ORANGE = (98, 98, 98), (244, 108, 14)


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


def fit(text, size, width=MAX_WIDTH, max_lines=3):
    """최대 max_lines줄에 들어갈 때까지 글자를 줄인다."""
    for s in range(size, 159, -8):
        f = font("Bold", s)
        if lines := wrap(text, f, width, max_lines):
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


def headline_fit(text):
    """표지 제목은 두 줄까지. 캡션도 같은 줄바꿈을 쓴다."""
    return fit(clean(text), 268, 3520, max_lines=2)


def briefing(day, headline, titles, path):
    image = Image.open(A / "briefing_bg.png").convert("RGB")
    draw = ImageDraw.Draw(image)
    medium = font("Medium", 150)
    date = f"{day:%Y.%m.%d}({'월화수목금토일'[day.weekday()]})"
    put(draw, 3980 - medium.getbbox(date)[2], 467, date, medium, ORANGE)
    for i, text in enumerate(titles):
        put(draw, 337, 2564 + 293 * i, ellipsize(clean(text), medium, MAX_WIDTH), medium, GRAY)
    lines, f = headline_fit(headline)
    for i, line in enumerate(lines):  # 마지막 줄 위치를 고정하고 위로 쌓는다
        top = 4155 - 436 * (len(lines) - 1 - i)
        draw.rectangle((316, top - 63, 394 + f.getlength(line) + 86, top + 304), fill=ORANGE)
        put(draw, 394, top, line, f, "white")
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
