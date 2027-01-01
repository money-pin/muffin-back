"""12:00 (못 올린 날은 17:00에 다시) - 미리보기에 '승인' 답장이 있으면 캐러셀로 게시한다."""
import json, os, sys, time
from datetime import datetime
from pathlib import Path
from zoneinfo import ZoneInfo
import requests
from common import CHAT, SLIDES, notify, telegram

API = "https://graph.facebook.com/v27.0"


def approved(message_id):
    for update in telegram("getUpdates", data={"limit": 100, "offset": -100}):
        m = update.get("message", {})
        # 같은 채팅에서 오늘 미리보기 뒤에 온 '승인'만 인정한다.
        if str(m.get("chat", {}).get("id")) == CHAT() and m.get("message_id", 0) > message_id and m.get("text", "").strip() == "승인":
            return True
    return False


def call(method, path, **params):
    params["access_token"] = os.environ["IG_TOKEN"]
    key = "params" if method == "get" else "data"
    response = requests.request(method, f"{API}/{path}", timeout=60, **{key: params})
    if not response.ok:
        raise RuntimeError(f"인스타 API 실패: {response.status_code} {response.text}")
    return response.json()


def wait(container):
    for _ in range(30):
        status = call("get", container, fields="status_code")["status_code"]
        if status == "FINISHED":
            return
        if status in ("ERROR", "EXPIRED"):
            break
        time.sleep(5)
    raise RuntimeError("인스타가 이미지를 처리하지 못했어요.")


def main():
    day = datetime.now(ZoneInfo("Asia/Seoul")).date().isoformat()
    out = Path(os.environ["MEDIA_DIR"]) / day
    if (out / "published").exists():
        return
    if not (out / "manifest.json").exists():
        notify("오늘 미리보기가 없어서 게시하지 않았어요.")
        return
    if not approved(json.loads((out / "manifest.json").read_text())["message_id"]):
        retry = datetime.now(ZoneInfo("Asia/Seoul")).hour < 16
        next_step = "16:00에 미리보기를 다시 보낼게요." if retry else "오늘은 더 올리지 않아요."
        notify(f"'승인' 답장이 없어서 게시하지 않았어요. {next_step}")
        return
    user = os.environ["IG_USER_ID"]
    base = f"{os.environ['MEDIA_BASE_URL']}/{day}"
    children = [call("post", f"{user}/media", image_url=f"{base}/{i}.jpg", is_carousel_item="true")["id"] for i in range(1, SLIDES + 1)]
    for child in children:
        wait(child)
    text = (out / "caption.txt").read_text(encoding="utf-8")
    carousel = call("post", f"{user}/media", media_type="CAROUSEL", children=",".join(children), caption=text)["id"]
    wait(carousel)
    call("post", f"{user}/media_publish", creation_id=carousel)
    (out / "published").write_text(carousel)
    notify("인스타에 게시했어요 ✅")


if __name__ == "__main__":
    try:
        main()
    except Exception as error:
        # 요청 예외에는 토큰이 든 URL이 섞일 수 있어 종류만 보낸다.
        # RuntimeError는 토큰 없이 우리가 만든 메시지라 원인을 그대로 남긴다.
        detail = str(error) if isinstance(error, RuntimeError) else ""
        print(type(error).__name__, detail)
        notify(f"게시에 실패했어요: {type(error).__name__} {detail}\nActions 로그와 인스타 계정을 확인해 주세요.")
        sys.exit(1)
