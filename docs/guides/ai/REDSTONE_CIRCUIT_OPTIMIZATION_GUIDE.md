# 레드스톤 회로 최적화 가이드

이 가이드는 LLM 기반 agent가 레드스톤 회로를 이해하고, 기능을 유지하면서 더 compact한 회로를 만들도록 돕기 위한 기준입니다.

## 핵심 원칙

1. 긴 redstone dust chain을 먼저 줄입니다.
2. observer, repeater, comparator, piston을 목적에 맞게 사용합니다.
3. 토치 타워/불필요한 인버터는 가능한 한 압축합니다.
4. 제어부와 동작부를 분리해 배선을 짧게 유지합니다.
5. 기능이 같다면 더 작은 footprint를 우선합니다.

## 입력으로 넣을 것

- 회로의 블록 목록
- schematic / clipboard 블록 좌표
- 회로의 목적(예: 자동문, 농장, 저장소, 숨겨진 문)
- 허용 가능한 블록 제한

## LLM이 봐야 하는 요약

권장 summary 예시:

```text
redstone circuit: 84 blocks, 12x5x9 bounds, density=0.15, compactness=62/100, components=signal=28 | control=10 | power=6, hints=긴 redstone dust run을 repeater/observer로 분절...
```

## agent 출력 목표

- 기능 유지
- 신호 안정성 유지
- 배선 길이 감소
- 회로 면적 감소
- 유지보수성 향상

## 사용 위치

- `ai/logic`의 레드스톤 분석 유틸
- `ai/logic`의 `redstone` 모듈
- `ai/logic`의 validation 단계
