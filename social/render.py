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
MAX_WIDTH, TITLE_SIZE = 3600, 283


def font(weight, size):
    return ImageFont.truetype(str(A / "fonts" / f"Pretendard-{weight}.otf"), size)


def wrap(text, f):
    """줄 수가 가장 적고 길이가 고르게 나눈다(짧지 않으면 최소 두 줄, 최대 세 줄). 안 되면 None."""
    if f.getlength(text) <= MAX_WIDTH * 0.7:
        return [text]
    words = text.split()
    for count in (2, 3):
        options = []
        for cuts in combinations(range(1, len(words)), count - 1):
            edges = (0, *cuts, len(words))
            lines = [" ".join(words[i:j]) for i, j in zip(edges, edges[1:])]
            if max(map(f.getlength, lines)) <= MAX_WIDTH:
                options.append(lines)
        if options:
            return min(options, key=lambda o: max(map(f.getlength, o)))
    return [text] if f.getlength(text) <= MAX_WIDTH else None


def title(image, text):
    text = text.strip().rstrip(".").replace("…", "⋯")
    size = TITLE_SIZE
    while (lines := wrap(text, font("Bold", size))) is None:
        size -= 8
        if size < 160:
            raise ValueError(f"제목이 너무 깁니다: {text}")
    draw, f = ImageDraw.Draw(image), font("Bold", size)
    top = 1992 - 198 * (max(len(lines), 2) - 1)  # 두 줄 기준 중심을 유지한다
    for i, line in enumerate(lines):
        draw.text((2160, top + 396 * i), line, font=f, fill="black", anchor="mm")


def save(image, path):
    image.resize((1080, 1350), Image.LANCZOS).save(path, quality=95)


def briefing(headline, path):
    image = Image.open(A / "briefing_bg.png").convert("RGB")
    title(image, headline)
    save(image, path)


def news(text, sector, path):
    image = Image.open(A / "news_bg.png").convert("RGB")
    title(image, text)
    name, suffix = SECTORS[sector]
    icon = Image.open(A / "icons" / f"{sector}.png").convert("RGBA")
    box = icon.getbbox()
    icon = icon.crop((box[0], 0, box[2], icon.height))
    draw, f = ImageDraw.Draw(image), font("Medium", 219)
    a, c = f.getlength(name), f.getlength(suffix)
    x = 2160 - (a + 29 + icon.width + 80 + c) / 2
    y = 4218 - draw.textbbox((0, 0), "가", font=f)[1]
    draw.text((x, y), name, font=f, fill="black")
    image.paste(icon, (round(x + a + 29), 4193), icon)
    draw.text((x + a + 29 + icon.width + 80, y), suffix, font=f, fill="black")
    image.paste(Image.open(A / "buttons.png"), (1100, 4500))
    save(image, path)
