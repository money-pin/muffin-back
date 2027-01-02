# 인스타 자동 게시

11:00 미리보기(텔레그램) → 12:00 자동 게시 (브리핑 1장 + 뉴스 3장 + 마무리 1장).
올리지 않으려면 게시 전에 봇에게 `취소`라고 보냅니다. 마음을 바꾸면 게시 전에 `승인`을 보냅니다.
12:00 게시가 실패한 날은 16:00 미리보기 → 17:00 게시로 한 번 더 합니다. 게시했거나 취소한 날은 건너뜁니다.

## 설정
1. 서버: AWS SSM Parameter Store에 `SOCIAL_API_KEY`(긴 무작위 문자열)를 추가하고 배포한다.
2. 인스타: 프로페셔널 계정으로 전환하고, Meta 개발자 앱(Instagram API with Unified Login)에
   비즈니스 포트폴리오를 연결한 뒤 `instagram_content_publish` 권한의 토큰과 인스타 계정 ID를 발급한다.
3. 텔레그램: @BotFather로 봇을 만들고, 봇에게 아무 말이나 보낸 뒤 채팅 ID를 확인한다.
4. GitHub 저장소 Settings → Secrets → Actions: `SOCIAL_API_KEY`, `IG_USER_ID`, `IG_TOKEN`,
   `TELEGRAM_TOKEN`, `TELEGRAM_CHAT_ID`.
5. cron-job.org: 매일 11:00, 12:00 (Asia/Seoul)에
   `POST https://api.github.com/repos/money-pin/muffin-back/actions/workflows/instagram.yml/dispatches`
   본문 `{"ref":"dev","inputs":{"mode":"preview"}}` (12:00은 `publish`).
   헤더 `Authorization: Bearer <이 저장소의 Actions 쓰기 권한만 가진 토큰>`.

## 알아둘 것
- 토큰 만료일은 발급 화면에서 확인한다. 만료되면 다시 발급해 `IG_TOKEN`을 바꾼다.
- 만든 이미지는 `ig-media` 브랜치에 공개로 쌓인다.
- 글꼴: Pretendard (SIL OFL, `assets/fonts/LICENSE.txt`).
