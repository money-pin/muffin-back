"""11:00 (못 올린 날은 16:00에 다시) - 데이터를 받아 이미지와 캡션을 만들고 텔레그램으로 보낸다."""
import json, os, sys
from datetime import datetime
from pathlib import Path
from zoneinfo import ZoneInfo
import requests
import render
from common import CHAT, SLIDES, last_reply, notify, telegram

WEEKDAYS = "월화수목금토일"


def caption(day, headline, sectors):
    lines, _ = render.headline_fit(headline)  # 표지와 같은 줄바꿈
    quote = "\n".join(lines).rstrip(".")
    tags = ["#머핀", "#경제뉴스", "#주식"]
    tags += [f"#{render.SECTORS[s][0]}{'주' if render.SECTORS[s][1] == '주가는' else ''}" for s in dict.fromkeys(sectors) if s]
    return (
        "한 장씩 맛보는 갓 구운 경제 뉴스 🧁\n\n"
        f"“{quote}”\n\n"
        f"📆 {day.year}년 {day.month}월 {day.day}일 {WEEKDAYS[day.weekday()]}요일\n\n"
        "이 소식이 내 주식에 호재일까, 악재일까?\n"
        "정답과 자세한 내용은 ‘머핀’ 앱에서 확인할 수 있어요!\n\n"
        "▶ 프로필 링크에서 바로 다운로드\n\n" + " ".join(tags)
    )


def build(data, out):
    today = datetime.now(ZoneInfo("Asia/Seoul")).date()
    if data["date"] != today.isoformat():
        raise ValueError("서버 날짜가 오늘이 아닙니다.")
    if not data["headline"]:
        raise ValueError("오늘의 브리핑이 아직 없습니다.")
    if len(data["news"]) < 3:
        raise ValueError(f"뉴스가 {len(data['news'])}개뿐입니다.")
    out.mkdir(parents=True, exist_ok=True)
    render.briefing(today, data["headline"], [n["title"] for n in data["news"]], out / "1.jpg")
    for i, item in enumerate(data["news"], 2):
        render.news(item["title"], item.get("summary") or "", item["sectorCode"], out / f"{i}.jpg")
    render.outro(out / f"{SLIDES}.jpg")
    text = caption(today, data["headline"], [n["sectorCode"] for n in data["news"]])
    (out / "caption.txt").write_text(text, encoding="utf-8")
    return text


def main():
    response = requests.get(os.environ["MUFFIN_API_URL"], headers={"X-Social-Key": os.environ["SOCIAL_API_KEY"]}, timeout=30)
    response.raise_for_status()
    data = response.json()
    out = Path(os.environ["MEDIA_DIR"]) / data["date"]
    if (out / "published").exists():
        print("오늘 게시물은 이미 올라갔어요.")  # 16:00 재시도는 조용히 넘어간다
        return
    manifest = out / "manifest.json"
    if (out / "cancelled").exists() or (manifest.exists() and last_reply(json.loads(manifest.read_text())["message_id"]) == "취소"):
        out.mkdir(parents=True, exist_ok=True)
        (out / "cancelled").touch()
        print("오늘은 취소했어요.")
        return
    text = build(data, out)
    files = {f"p{i}": (out / f"{i}.jpg").open("rb") for i in range(1, SLIDES + 1)}
    media = [{"type": "photo", "media": f"attach://{name}"} for name in files]
    telegram("sendMediaGroup", data={"chat_id": CHAT(), "media": json.dumps(media)}, files=files)
    deadline = "12:00" if datetime.now(ZoneInfo("Asia/Seoul")).hour < 12 else "17:00"
    sent = notify(text + f"\n\n———\n{deadline}에 자동으로 게시해요. 올리지 않으려면 그 전에 '취소'라고 답장하세요.")
    manifest.write_text(json.dumps({"message_id": sent["message_id"], "auto": True}))


if __name__ == "__main__":
    try:
        main()
    except Exception as error:
        notify(f"미리보기를 만들지 못했어요: {type(error).__name__} {error if isinstance(error, ValueError) else ''}")
        sys.exit(1)
