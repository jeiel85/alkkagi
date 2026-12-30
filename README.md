<img src="docs/icon.webp" width="112" align="right" alt="알까기 아이콘">

# 알까기 — 튕기기 물리 게임

책상 위 물건들과 벌이는 알까기. 알을 뒤로 당겼다 놓아 지우개, 병뚜껑, 자명종을 책상 밖으로 떨어뜨리고, 책상을 비울 때마다 재주를 하나 배워 다음 책상으로 갑니다.

**[소개 페이지](https://jeiel85.github.io/alkkagi/)** · [개인정보처리방침](https://jeiel85.github.io/alkkagi/privacy.html)

| 영어 이름 | 장르 | 기기 | 기술 | 상태 |
|---|---|---|---|---|
| Alkkagi | 튕기기 물리 게임 | Android 8.0 이상 | Kotlin · libGDX | Google Play 비공개 테스트 제출 |

- 패키지: `com.jeiel85.alkkagi` (디버그는 `.debug`). Google Play 비공개 테스트에 올립니다([docs/PLAY_RELEASE.md](docs/PLAY_RELEASE.md)). GitHub에는 소스만 있고 APK는 내지 않습니다.
- 0.2.1까지는 두 사람이 바둑알을 번갈아 튕기는 판이었습니다. 0.3.0에서 규칙·그림·소리·엔진을 모두 새로 만들었습니다([docs/DECISIONS.md](docs/DECISIONS.md)).

![화면](docs/screens.jpg)

## 놀이

- **튕기기**: 알을 뒤로 당겼다 놓습니다. 멀리 당길수록 세고, 알이 갈 길과 맞은 물건이 갈 길이 보입니다.
- **물건의 차례**: 물건마다 덤벼들 때까지 남은 차례가 숫자로 붙어 있습니다. `!`가 뜬 것은 다음에 알을 들이받습니다.
- **한 번 더**: 한 번에 둘을 떨어뜨리면 물건들은 쉬고 한 번 더 튕깁니다. 잇따라 하려면 셋, 넷으로 늘어납니다.
- **책상 쾅**: 부딪힐 때마다 차고, 다 차면 주먹으로 책상을 내리쳐 물건을 가장자리로 밀어냅니다.
- **알**: 떨어진 알은 사라집니다. 책상을 비우면 하나가 돌아옵니다. 다 떨어지면 끝나고, 지면 광고를 보고(광고를 없앤 사람은 바로) 한 번 세 알을 더 받습니다.
- **네 곳**: 교실 책상, 부엌 도마, 작업대, 할머니 반닫이. 곳마다 물건 다섯이 다르고 다섯째 책상에 주인이 있습니다. 책상은 구멍이 나거나 가운데가 잘록하거나 치울 수 없는 것이 놓여 있기도 합니다.
- **재주** 14가지, **필통**에서 동전으로 사는 준비물 5종과 알 6종, 떨어뜨린 물건을 모으는 목록.
- **과제** 30개가 셋씩 걸립니다. 놀던 중에 끝내면 바로 보상을 받고, 새 과제는 그 판이 끝난 뒤에 옵니다.

## 구조

규칙과 화면을 나눈 두 층입니다. 화면은 규칙(`Run`)이 내놓는 사건(`Event`)만 듣고 그림·소리·진동으로 바꿉니다. 규칙은 화면 없이 시험하고, 봇이 화면 없이 수백 판을 할 수 있습니다. 부딪힘은 정해진 시간 간격으로만 셈하고 우연이 없어, 세상을 베껴 미리 튕겨 보면(길 보여 주기, 잘하는 봇) 진짜와 똑같이 끝납니다. 안드로이드에 관한 것은 `Host`·`Trade` 인터페이스 너머에 있어, 같은 게임이 PC 창에서도 그대로 돌고 그 창에서 화면을 찍습니다.

| 모듈 / 꾸러미 | 책임 |
| --- | --- |
| `game` `core/Things.kt` | 네 곳과 물건 21가지의 크기·무게·버릇, 책상의 모양 |
| `game` `core/World.kt` | 책상 하나 위의 물리: 미끄러짐, 부딪힘, 떨어짐, 재주가 바꾸는 것, 갈 길 미리 보기 |
| `game` `core/Rules.kt` | 균형을 정하는 숫자와 재주의 목록 |
| `game` `core/Run.kt` | 한 판: 누구 차례인지, 물건이 하는 일, 한 번 더, 주먹, 책상을 차리고 넘어가기 |
| `game` `core/Save.kt`, `Breaks.kt` | 판 뒤에 남는 것(기록·동전·준비물·알·떨어뜨린 물건) / 전면 광고 간격 |
| `game` `core/Goals.kt` | 과제 목록과 세는 법, 놀이를 지켜보며 세기(`Watch`) |
| `game` `core/Bots.kt` | 솜씨가 다른 손 셋으로 균형 재기 |
| `game` `view/Game.kt` | 어느 화면이 떠 있는지와 그 단추들, 재주 고르기, 저장 |
| `game` `view/Board.kt` | 책상의 모습과 손맛(당기기, 느려지는 시간, 떨어지는 물건, 주먹) |
| `game` `view/Slab.kt`, `Faces.kt`, `Bits.kt` | 어떤 모양이든 또렷한 책상(셰이더) / 장난감 눈과 팔다리와 표정 / 먼지와 종잇조각과 글자 |
| `game` `view/Tasks.kt` | 과제 줄과, 끝냈을 때 내려오는 알림 |
| `game` `view/Ui.kt`, `Kit.kt`, `Ears.kt`, `Words.kt` | 단추와 판 / 그림·글자·도형 / 소리와 음악 / 이름과 설명 |
| `app` | 안드로이드 껍데기, 광고(`shop/Ads.kt`)와 결제(`shop/Shop.kt`) |
| `desktop` | PC 창, 스스로 노는 모습과 모든 화면을 찍는 도구 |

저장(`desk` SharedPreferences)은 `save`(`3;최고 점수;가장 많이 비운 책상;한 횟수;동전;준비물…;알…;쓰는 알;물건마다 떨어뜨린 횟수…`), `run`(하던 판), `goals`(`1;끝냈는지…;걸린 셋;얼마나 했는지`), `sound`, `music`, `feel`입니다. 광고를 없앴는지는 전부터 쓰던 `play`의 `noads`에 있습니다.

## 만들고 확인하기

```powershell
.\gradlew.bat :game:test                       # 규칙과 저장, 솜씨 순서(아무렇게나 < 가까운 것부터 < 생각해서)
.\gradlew.bat :desktop:play                    # PC 창에서 해 보기
.\gradlew.bat :app:assembleDebug
```

- `tools/film.sh <seed> <부터> <까지> <간격> [몇째 책상]`, `tools/film.sh pages`: 창 없이 찍어 `build/film/sheet.jpg`로 모읍니다. 먼저 `:desktop:path`를 빌드합니다.
- `.\gradlew.bat :desktop:play --args="monkey <seed> <분>"`: 창 없이 아무 단추나 누르고 아무 데나 끌며 그만큼 논 뒤, 멈추거나 없는 소리를 찾거나 누를 것이 없어지면 마지막에 한 일과 함께 오류로 끝납니다.
- `tools/play.py`: 에뮬레이터에서 처음부터 끝까지 눌러 봅니다. GitHub Actions `check`가 디버그판과 배포판을 나눠 돌립니다.
- 그림: `art/STYLE.md`가 기준이고 `art/new/`가 원본입니다(이미지 생성 도구로 그림). `tools/art.py`가 오려 `assets/gfx`에 넣습니다. 종이로 된 판과 제목은 `tools/paper.py`가 셈으로 만듭니다.
- 소리: `tools/sound.py`가 전부 합성합니다(돌, 고무, 양철, 고무줄, 주먹, 마림바와 휘파람. 녹음이나 외부 음원 없음).
- 글꼴: Black Han Sans, Pretendard의 일부(SIL OFL 1.1, `assets/fonts/OFL-*.txt`).

광고는 Google의 시험용 ID라 수익이 없고, `remove_ads` 상품은 아직 등록하지 않았습니다. 진짜로 켜기 전에 할 일은 [BACKLOG.md](BACKLOG.md)에 있습니다.
