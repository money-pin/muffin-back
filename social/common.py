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
