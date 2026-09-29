# 03. 패키지 응집도 & 결합도 원칙 (REP, CCP, CRP, ADP, SDP, SAP)

> **"클래스를 어떤 기준으로 같은 패키지에 묶고, 패키지 간의 의존성은 어떻게 관리해야 하는가?"**  
> Robert C. Martin(Uncle Bob)이 정립한 컴포넌트 설계 원칙은 단일 클래스(SOLID)를 넘어 **패키지, 모듈, 라이브러리 경계를 설계하는 나침반**이 되어 줍니다.

---

## 1. 해결하려는 문제 (Problem & Motivation)

### 🚨 "패키지 난개발과 산탄총 수술 (Shotgun Surgery & Cyclic Hell)"
프로젝트 규모가 커지면서 대부분의 팀이 다음과 같은 구조적 고통을 겪습니다:

1. **산탄총 수술 (Shotgun Surgery):** 기능 하나를 수정하거나 추가할 때 5~6개 이상의 패키지/모듈을 동시에 열어서 수정해야 함.
2. **불필요한 재컴파일 & 재배포:** 특정 클래스 하나만 바꿨을 뿐인데, 엉뚱한 클래스들을 함께 임포트하고 있어서 시스템 절반이 재빌드/재배포됨.
3. **순환 의존성 고리 (Cyclic Dependency):** `A 패키지 ➔ B 패키지 ➔ C 패키지 ➔ A 패키지` 형태로 꼬여서 특정 모듈만 떼어내어 테스트하거나 재사용하는 것이 불가능함.

---

## 2. 핵심 원리 및 멘탈 모델 (Mental Model & Architecture)

컴포넌트 설계 원칙은 크게 **"무엇을 묶을 것인가(응집도 3원칙)"**와 **"어떻게 연결할 것인가(결합도 3원칙)"**로 나뉩니다.

---

### ① 컴포넌트 응집도 3원칙 (어떤 클래스를 한 패키지에 넣을까?)

```mermaid
graph TD
    REP["REP (재사용/릴리스 등가 원칙)<br/>'재사용 단위 = 릴리스 단위'"]
    CCP["CCP (공통 폐쇄 원칙)<br/>'동일한 이유로 변경되면 묶어라'"]
    CRP["CRP (공통 재사용 원칙)<br/>'같이 쓰이지 않으면 쪼개라'"]

    REP <-->|"장력 (Tension)"| CCP
    CCP <-->|"장력 (Tension)"| CRP
    CRP <-->|"장력 (Tension)"| REP
```

* **REP (Reuse/Release Equivalence Principle - 재사용/릴리스 등가 원칙)**
  * *"재사용 단위는 릴리스 단위와 같다."*
  * 버전 번호가 매겨지고 릴리스 노트로 추적되는 단위로 묶어야 재사용자가 신뢰하고 가져다 쓸 수 있습니다.
* **CCP (Common Closure Principle - 공통 폐쇄 원칙)**
  * *"동일한 시점에 동일한 이유로 변경되는 클래스들을 한 패키지로 묶어라."* (컴포넌트 수준의 **SRP**)
  * 비즈니스 요구사항이 바뀔 때 수정 범위가 **단 하나의 패키지/모듈** 안에서 끝나도록 응집시킵니다.
* **CRP (Common Reuse Principle - 공통 재사용 원칙)**
  * *"사용하지 않는 것에 의존하지 마라."* (컴포넌트 수준의 **ISP**)
  * 클래스 하나만 필요한데 패키지 안의 다른 수십 개 클래스까지 강제로 의존하게 만들지 말고 분리해야 합니다.

> ⚖️ **장력의 균형 (Tension Triangle):**  
> 초기 개발 단계에서는 유지보수 비용을 줄이기 위해 **CCP**에 집중하고, 프로젝트가 성숙해지고 라이브러리화될수록 **REP**와 **CRP** 쪽으로 무게 중심을 이동합니다.

---

### ② 컴포넌트 결합도 3원칙 (패키지 간의 관계는 어떠해야 할까?)

#### 1. ADP (Acyclic Dependencies Principle - 비순환 의존성 원칙)
* **규칙:** 컴포넌트 의존성 그래프에는 절대로 **순환(Cycle)**이 있어서는 안 됩니다 (반드시 DAG: Directed Acyclic Graph).
* **해결책:** 순환이 생기면 **DIP(인터페이스 역전)**를 적용하거나, 두 컴포넌트가 공통으로 의존하는 **새로운 하위 패키지**를 추출합니다.

```mermaid
flowchart LR
    subgraph Bad["❌ 순환 의존 발생"]
        direction LR
        P1["Package A"] --> P2["Package B"]
        P2 --> P1
    end

    subgraph Good[" DIP 적용으로 순환 끊기"]
        direction LR
        PA["Package A<br/>(Interface 선언)"]
        PB["Package B<br/>(Interface 구현)"]
        PB --> PA
    end
```

#### 2. SDP (Stable Dependencies Principle - 안정된 의존성 원칙)
* **규칙:** **"더 안정된(변경하기 어려운) 방향으로 의존하라."**
* **불안정성 지표 ($I$):**
  $$I = \frac{C_{out}}{C_{in} + C_{out}}$$
  * $C_{in}$ (들어오는 의존성): 나를 의존하는 외부 패키지 수
  * $C_{out}$ (나가는 의존성): 내가 의존하는 외부 패키지 수
  * $I = 0$ (완전 안정: 나를 바라보는 곳이 많아 변경하기 극도로 어려움)
  * $I = 1$ (완전 불안정: 나를 바라보는 곳이 없어 자유롭게 변경 가능)
* **설계 지침:** 자주 바뀌는 컴포넌트($I \approx 1$)가 덜 바뀌는 컴포넌트($I \approx 0$)를 바라보아야 합니다.

#### 3. SAP (Stable Abstractions Principle - 안정된 추상화 원칙)
* **규칙:** **"안정된 컴포넌트는 추상적이어야 하고, 불안정한 컴포넌트는 구체적이어야 한다."**
* 변경하기 어려운 안정적인 컴포넌트($I \approx 0$)가 구체 클래스로 꽉 차 있으면 확장이 불가능합니다. 따라서 **인터페이스와 추상 클래스** 위주로 구성되어야 확장(OCP)이 가능합니다.
* **주계열선(Main Sequence):** 안정성($I$)과 추상화 정도($A$)가 균형을 이루는 대각선 라인에 패키지들이 위치해야 시스템이 건강합니다.

---

## 3. Before & After 구조 예시

### ❌ Before: 기술 계층 중심 분할 (Layer-by-Layer)
```text
dev.buildpali
├── controllers/      // 모든 기능의 컨트롤러/커맨드
│   ├── SelectionCommand.java
│   └── BrushCommand.java
├── services/         // 모든 기능의 서비스 (서로 뒤엉킴)
│   ├── SelectionService.java ──(참조)──► BrushService.java
│   └── BrushService.java     ──(순환)──► SelectionService.java 💣 (ADP 위반)
└── models/           // 모든 데이터 모델이 한곳에
    ├── Selection.java
    └── BrushPattern.java
```
* **문제점:** Selection 기능의 스펙이 바뀌었을 뿐인데 `controllers`, `services`, `models`를 모두 헤집어야 함 (CCP 위반). 두 서비스 간 순환 참조 발생 (ADP 위반).

---

###  After: 도메인 응집(Feature) + 추상화 분리
```text
dev.buildpali
├── api (A=1, I=0: 완전 안정 추상화 모듈)
│   └── dev.buildpali.api.edit
│       └── EditOperation.java (Interface)
│
├── core:selection (CCP 만족: Selection 관련 변경이 이 패키지 안에서 완결)
│   ├── SelectionCommand.java
│   ├── SelectionService.java
│   └── SelectionModel.java
│
└── core:brush (SDP/ADP 만족: Brush는 api 인터페이스를 통해 selection과 간접 협력)
    ├── BrushCommand.java
    └── BrushService.java ──► (EditOperation 인터페이스 의존)
```
* `Selection`과 `Brush`는 독립적으로 릴리스 및 컴파일 가능.
* 순환 의존성이 완전히 제거되고 의존성 화살표가 안정된 `api` 방향으로만 흐름.

---

## 4. 트레이드오프 및 안티패턴 (Trade-offs & Traps)

### ⚠️ 트레이드오프
1. **과도한 패키지 쪼개기 (Micro-Package Hell):**
   * 클래스 1~2개 단위로 패키지를 너무 잘게 쪼개면 디렉터리 트리만 깊어지고 인지 부하가 급증합니다.
2. **고통의 구역 (Zone of Pain):**
   * 너무 많은 컴포넌트가 의존하는 패키지($I \approx 0$)인데, 추상화가 전혀 되어 있지 않은 거대 구체 클래스인 경우 시스템 전체의 변경을 가로막는 병목이 됩니다.

### 🚫 흔한 안티패턴
* **무용의 구역 (Zone of Uselessness):**
  * 아무도 의존하지 않는데($I \approx 1$), 쓸데없이 4~5단계의 인터페이스와 제네릭으로 과도하게 추상화($A \approx 1$)해 둔 패키지 (YAGNI 위반).
* **공통 모듈 덤핑 (utils / common 쓰레기통):**
  * 어디 넣을지 모호한 클래스들을 `common` 패키지에 다 때려박아, 모든 컴포넌트가 `common`을 의존하게 만들어 결합도를 망치는 행위.

---

## 5. 관련 개념 및 실무 연결 고리

| 아키텍처 / 기술 | 패키지 원칙과의 연계 |
| :--- | :--- |
| **Gradle / Maven Multi-Module** | BuildPali 프로젝트의 `:api` 모듈은 $I=0, A=1$(완전 안정/추상)을 만족하도록 설계되어 컴파일 안정성의 중심축 역할을 합니다. |
| **Java 9 JPMS (Module System)** | 패키지의 공개 범위(`exports`)와 의존 선언(`requires`)을 컴파일러 수준에서 검증하여 CRP/ADP를 강제하는 도구. |
| **ArchUnit (아키텍처 단위 테스트)** | 코드 레벨에서 패키지 간 순환 참조가 생기거나, 불안정한 패키지를 의존하는 위반을 CI/CD 파이프라인에서 자동 차단하는 도구. |
