<p align="center">
  <a href="https://0lucid0.github.io/BuildPali/"><img src="docs/assets/images/lang-ko-on.svg" height="60" alt="한국어 문서"></a>
  &nbsp;
  <a href="https://0lucid0.github.io/BuildPali/en/"><img src="docs/assets/images/lang-en.svg" height="60" alt="English docs"></a>
</p>

<p align="center"><a href="README.en.md">This page in English</a></p>

# 빌드빨리 (BuildPali)

마인크래프트에서 크게, 빠르게 짓기 위한 건축 모드입니다. 화면을 보며 마우스로 짓는 에디터와 `/bp` 명령을 함께 제공하고, 어느 쪽으로 해도 결과가 같습니다.

**[5분 만에 시작하기](https://0lucid0.github.io/BuildPali/guides/user-guides/GETTING_STARTED/)** · [사용 설명서](https://0lucid0.github.io/BuildPali/) · [하고 싶은 일로 명령 찾기](https://0lucid0.github.io/BuildPali/spec/COMMANDS/)

![에디터 화면: 가운데에 선택한 건물과 화살표 손잡이, 왼쪽에 도구, 오른쪽에 월드 설정](docs/assets/images/shot-editor-hero.png)

> **아직 릴리즈 전입니다.** 내려받을 파일은 준비 중이고, 지금은 [직접 빌드](#직접-빌드하기)해서 써 볼 수 있습니다.

## 이런 것을 할 수 있습니다

| | |
|---|---|
| ![위로 갈수록 밝아지는 탑 두 개와 낡은 성벽](docs/assets/images/shot-edit-patterns.png)<br>**블록을 섞어 벽과 탑을 칠하기**<br>비율, 그라데이션, 노이즈로 섞습니다 | ![고리, 피라미드, 원뿔, 반구와 둥근 미로](docs/assets/images/shot-generate-shapes.png)<br>**도형과 미로 만들기**<br>크기와 재료만 정하면 됩니다 |
| ![꽃과 나무를 심은 언덕](docs/assets/images/shot-near-sculpt.png)<br>**땅을 빚고 꾸미기**<br>언덕을 올리고 풀과 꽃, 나무를 심습니다 | ![복사한 건물을 돌려서 옆에 붙여넣은 모습](docs/assets/images/shot-clipboard-paste.png)<br>**복사해서 돌려 붙이기**<br>설계도 파일로 저장하고 불러올 수도 있습니다 |

- **실수해도 괜찮습니다.** `Ctrl+Z`나 `/bp history undo`로 되돌립니다. 선택한 영역만 골라 되돌릴 수도 있습니다.
- **명령을 외우지 않아도 됩니다.** 에디터에서 `Ctrl+P`로 찾거나, 채팅에서 `/bp`를 치고 `Tab`을 누르세요.
- **WorldEdit에서 쓰던 `//set`, `//copy`도 그대로 됩니다.** [WorldEdit에서 오기](https://0lucid0.github.io/BuildPali/guides/user-guides/FROM_WORLDEDIT/)

## 처음 해 보기

크리에이티브 모드에서 합니다.

**화면으로:** `오른쪽 Shift`로 에디터를 열고, 왼쪽의 선택 도구로 상자를 그린 뒤 재료를 고르고 아래쪽 막대에서 채우기를 누릅니다.

**명령으로:** 나무 도끼로 두 모서리를 좌클릭, 우클릭한 뒤 채웁니다.

```
/bp tool give selection
/bp edit set stone_bricks,mossy_stone_bricks
/bp history undo
```

## 설치에 필요한 것

- 마인크래프트 **1.21.1**, [Fabric Loader](https://fabricmc.net/use/)와 [Fabric API](https://modrinth.com/mod/fabric-api)
- 빌드빨리의 `core` 파일. 에디터 화면까지 쓰려면 `gui`도 함께 넣습니다.

| 파일 | 하는 일 | |
|---|---|---|
| `core` | 선택, 편집, 도형, 브러시, 복사, 되돌리기 | 필수 |
| `gui` | 에디터 화면 | 권장 |
| `3dio` | `.schem`, `.schematic`, `.litematic` 설계도 | 선택 |
| `terrain` | 지형 생성과 지형 브러시 | 선택 |
| `ai` | 말로 시키는 건축 도우미 (준비 중) | 선택 |

**서버에서는** `core`만 넣어도 모드가 없는 플레이어까지 명령을 쓸 수 있습니다. 에디터 화면은 각자 자기 게임에 `core`와 `gui`를 넣어야 열립니다. 권한과 제한은 [서버 관리 안내](https://0lucid0.github.io/BuildPali/guides/user-guides/SERVER_ADMIN_GUIDE/)에 있습니다.

## 더 알아보기

| 알고 싶은 것 | 안내 |
|---|---|
| 에디터 화면 사용법과 단축키 | [에디터 가이드](https://0lucid0.github.io/BuildPali/guides/user-guides/EDITOR_GUI_GUIDE/) |
| 영역 선택하고 채우기 | [선택](https://0lucid0.github.io/BuildPali/guides/user-guides/SELECTION_GUIDE/) · [편집](https://0lucid0.github.io/BuildPali/guides/user-guides/EDIT_GUIDE/) |
| 브러시와 도형 | [브러시](https://0lucid0.github.io/BuildPali/guides/user-guides/BRUSH_GUIDE/) · [도형과 미로](https://0lucid0.github.io/BuildPali/guides/user-guides/GENERATE_GUIDE/) |
| 블록을 섞고 골라 바꾸는 법 | [패턴](https://0lucid0.github.io/BuildPali/guides/reference/PATTERNS_REFERENCE/) · [마스크](https://0lucid0.github.io/BuildPali/guides/reference/MASKS_REFERENCE/) |
| Axiom을 쓰다 왔다면 | [Axiom에서 오기](https://0lucid0.github.io/BuildPali/guides/user-guides/FROM_AXIOM/) |
| 함께 쓸 수 있는 모드 | [모드 호환성](docs/guides/MOD_COMPATIBILITY.md) |
| 막혔을 때 | [자주 묻는 질문](https://0lucid0.github.io/BuildPali/guides/reference/FAQ/) |

버그를 찾았거나 바라는 기능이 있으면 [이슈](https://github.com/0LUCID0/BuildPali/issues)에 남겨 주세요.

## 직접 빌드하기

JDK 21이 필요합니다. 저장소를 받은 폴더에서 실행합니다.

```powershell
.\gradlew.bat assemble
```

만들어진 파일은 각 모듈의 `mod-fabric-1_21_1/build/libs/`에 있습니다. 이름이 `-sources`로 끝나는 것을 빼고 `mods` 폴더에 넣으세요.

코드를 고치거나 모드와 연동하고 싶다면 [기여 안내](CONTRIBUTING.md)와 [개발 문서](docs/README.md)를 보세요.

## 라이선스

[LGPL-3.0](LICENSE)입니다. 다른 모드가 연동할 때 쓰는 `api` 모듈은 [MIT](api/LICENSE)입니다.
