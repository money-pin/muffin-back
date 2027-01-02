import os
import requests

SLIDES = 5  # 브리핑 1 + 뉴스 3 + 마무리 1

CHAT = lambda: os.environ["TELEGRAM_CHAT_ID"]


def telegram(method, **kwargs):
    url = f"https://api.telegram.org/bot{os.environ['TELEGRAM_TOKEN']}/{method}"
    response = requests.post(url, timeout=60, **kwargs)
    if not response.ok:  # URL에 토큰이 있어 예외 메시지에 싣지 않는다
        raise RuntimeError(f"텔레그램 {method} 실패: {response.status_code} {response.text}")
    return response.json()["result"]


def notify(text):
    return telegram("sendMessage", data={"chat_id": CHAT(), "text": text})


def last_reply(message_id):
    """미리보기 뒤에 같은 채팅에서 마지막으로 온 '취소' 또는 '승인'. 없으면 None."""
    answer = None
    for update in telegram("getUpdates", data={"limit": 100, "offset": -100}):
        m = update.get("message", {})
        text = m.get("text", "").strip()
        if str(m.get("chat", {}).get("id")) == CHAT() and m.get("message_id", 0) > message_id and text in ("취소", "승인"):
            answer = text
    return answer
