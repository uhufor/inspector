# UI Inspector

[English](README.md) · **한국어**

**UI Inspector**는 안드로이드 개발 중 UI 레이아웃 요소를 시각적으로 검사할 수 있는 디버깅 오버레이 라이브러리입니다.

이 프로젝트는 서비스가 종료된 **Window VQA** 앱의 UI 검사(측정) 기능에서 영감을 받았습니다.

디버그 빌드에는 `inspector-runtime`을, 릴리스 빌드에는 검사 UI가 없는 `inspector-noop`을 사용합니다.

| 요소 측정 | 상대 거리 | View 속성 | Compose 속성 |
| :---: | :---: | :---: | :---: |
| <img src="./art/art_0.png" alt="요소 측정" width="190"> | <img src="./art/art_1.png" alt="상대 거리" width="190"> | <img src="./art/art_2.png" alt="View 속성" width="190"> | <img src="./art/art_3.png" alt="Compose 속성" width="190"> |

---

## 주요 기능

### 플로팅 트리거

| 위치 | 탭 동작 |
| :--- | :--- |
| 상단 커서 | 검사 모드를 켜거나 끕니다. |
| 가운데 DP / PX | 측정 단위를 전환합니다. 왼쪽 표시선이 현재 단위를 가리킵니다. |
| 하단 패널 | 선택한 요소의 속성창(Properties)을 열거나 닫습니다. |

트리거를 드래그한 뒤 놓으면 높이를 유지하며 왼쪽과 오른쪽 중 더 가까운 가장자리에 붙습니다. 같은 앱 프로세스에서 트리거를 다시 표시하면 마지막 위치가 복원됩니다.

검사를 종료하고 트리거를 숨기려면 화면 하단의 **×**가 빨간색으로 바뀔 때 놓으세요. 다시 표시하려면 `Inspector.showFloatingTrigger()`를 호출하세요.

<img src="./art/floating-trigger.gif" alt="트리거를 오른쪽에 붙인 뒤 하단의 ×로 끌어 닫기" width="300">

### 일반 검사 모드

- 검사 기능을 활성화하면 선택 가능한 UI 요소에 외곽선이 표시됩니다.
- 요소를 탭하면 다음 정보가 표시됩니다:
    - 해당 요소의 **가로 및 세로 크기**
    - **상위 뷰와의 거리** (위, 아래, 왼쪽, 오른쪽)
    - 모든 정보는 화면 위에 오버레이 형태로 나타납니다.

### 접근성 및 터치 영역 검사

Compose 요소나 Android View를 선택하고 트리거 하단의 패널 버튼을 누른 뒤 **속성창(Properties)**을 아래로 스크롤하세요.

- **Accessibility**에서 역할(`Role`), 콘텐츠 설명(`Desc.`), 활성 상태(`Enabled`), 입력 포커스 가능 여부(`Focusable`)를 확인합니다.
- **Touch Target**에서 레이아웃 크기(`Layout`)와 프레임워크가 제공하는 터치 영역 크기(`Touch`)를 비교합니다. 일반 검사 모드에서는 확장된 터치 영역을 하늘색 점선으로 표시합니다. 요소를 선택할 때는 기존 레이아웃 안쪽을 탭하세요.

예를 들어 24 × 24dp Compose 버튼도 터치 영역이 48 × 48dp로 확장되면 크기 검사를 통과합니다. `Minimum`은 Compose에 설정된 최소 터치 크기로, 버튼이 더 크면 `Touch`가 이 값보다 커질 수 있습니다. **48dp test**는 표시 단위를 PX로 바꿔도 48 × 48dp를 기준으로 판정합니다.

<img src="./art/touch-target.png" alt="24 × 24dp Compose 버튼의 48 × 48dp 터치 영역을 하늘색 점선으로 표시하고 속성창에 접근성 정보와 Pass 결과를 보여주는 화면" width="680">

| 결과 | 의미 |
| :--- | :--- |
| `Pass` | 터치 영역의 가로와 세로가 모두 48dp 이상입니다. |
| `Warning` | 가로 또는 세로가 48dp 미만입니다. |
| `Unknown` | 터치 영역 중첩, 부모의 터치 위임 등으로 정확한 판정이 어렵습니다. |
| `N/A` | 비활성 상태이거나 클릭과 롱클릭 동작이 모두 없는 요소입니다. |

Android 10(API 29) 이상에서 부모 View의 `TouchDelegate` 영역이 하나일 때만 `Parent TD`에 해당 크기가 표시됩니다. 어느 자식이 터치를 받는지 확인할 수 없어 판정은 `Unknown`으로 유지됩니다.

이 검사는 터치 영역의 크기만 평가합니다. 실제 동작은 샘플앱의 **Touch** 화면에서 검사 모드를 끄고 사각형 바로 바깥을 탭해 보세요. `Taps`와 `Last`에서 탭 횟수와 마지막으로 터치를 받은 요소를 확인할 수 있습니다.

### 상대 검사 모드

1. 기준 요소를 길게 누릅니다.
2. 비교할 요소를 탭합니다. 두 요소 간 거리가 0인 방향은 생략됩니다.
3. 기준 요소를 다시 길게 누르면 일반 검사 모드로 돌아갑니다.

### 뷰 시스템 호환성

- 다음 UI 트리 구조를 모두 지원합니다:
    - 전통적인 `XML` 기반 UI
    - `Jetpack Compose` 기반 UI

---

## Compose 제약사항

**Compose** 환경에서는 **SemanticsNode**를 통해 UI 요소를 추출합니다. 따라서 컴포저블 선언 시 Semantics를 생성하지 않는 노드는 선택 가능한 요소로 표시되지 않습니다. 아래 예시와 같이 SemanticsNode가 생성되도록 코드를 구성해야 합니다:

```kotlin
@Composable
fun Profile(profile: Profile, modifier: Modifier) {
  Box(
    modifier = Modifier
      .clearAndSetSemantics {} // 또는 .semantics {}
      .size(100.dp)
  ) {
      Image(
        painter = painterResource(id = R.drawable.ic_profile_placeholder),
        contentDescription = "profile holder", // 옵션 1
        modifier = Modifier
          // 또는 .semantics {}                 // 옵션 2
          .fillMaxSize(),
        contentScale = ContentScale.Crop
      )
  }
}
```

---

## 권한

이 라이브러리는 오버레이 UI를 표시하기 위해 **"다른 앱 위에 그리기"** 권한이 필요합니다.
앱의 `src/debug/AndroidManifest.xml`에서 `<manifest>` 아래에 다음 권한을 선언합니다.

```xml
<uses-permission android:name="android.permission.SYSTEM_ALERT_WINDOW" />
```

설치 후 기기 설정에서 해당 앱의 **다른 앱 위에 표시**를 허용한 뒤 `Inspector.install(context)`를 호출하세요.

---

## 부가 기능

### 스와이프로 선택 이동

작은 요소를 직접 누르기 어렵다면 가까운 요소를 먼저 탭한 뒤 검사 화면에서 스와이프하세요. 이동할 요소가 없으면 선택이 유지됩니다.

| 방향 | DFS (기본값) | 계층 탐색 (`HIERARCHICAL`) |
| :--- | :--- | :--- |
| ↑ 위 | 부모 | 부모 |
| ↓ 아래 | 첫 번째 자식 | 첫 번째 자식 |
| ← 왼쪽 | 깊이 우선 전위 순회의 이전 요소 | 이전 형제 |
| → 오른쪽 | 깊이 우선 전위 순회의 다음 요소 | 다음 형제 |

**같은 Card에서 오른쪽으로 한 번 스와이프**하면 DFS는 첫 자식인 **Title**로, 계층 탐색은 다음 형제인 **Button**으로 이동합니다.

![Card에서 오른쪽으로 스와이프할 때 DFS와 계층 탐색의 선택 결과](./art/swipe-navigation.svg)

샘플 앱에서 오른쪽으로 계속 스와이프하면 DFS는 버튼을 감싼 행에서 XML UI, COMPOSE UI, 다음 행 순으로 이동합니다.

<img src="./art/art_m_0.gif" alt="DFS에서 버튼 행과 자식 버튼을 순서대로 선택하는 예시" width="470">

### 상대 가이드 스타일(NONE/EDGE/FULL)

상대 검사 모드에서 가이드라인의 표현 방식을 스타일로 제어할 수 있습니다.

- **NONE**
    - 거리선, 화살표, 라벨만 표시합니다.
- **EDGE**
    - 두 요소의 가장 가까운 면에 짧은 엣지 가이드만 표시하고, 거리선과 라벨도 함께 표시합니다.
    - 요소 간 간격이 너무 좁으면 엣지 가이드는 생략됩니다.
- **FULL**
    - 두 요소의 상대 관계를 선형으로 보여주는 가이드라인을 표시합니다.
    - 두 요소가 완전히 분리된 경우에는 primary는 상대 면까지만, secondary는 전체 외곽까지 표시합니다.
    - 축 중 하나라도 겹치면 양쪽 모두 겹치는 투영 또는 인접 면까지만 표시합니다.
    - 한 요소가 다른 요소 내부에 완전히 포함된 경우, 내부 요소의 가이드라인은 바깥 요소의 면까지 연장됩니다.

| NONE | EDGE | FULL (기본값) |
| :---: | :---: | :---: |
| <img src="./art/art_m_1.gif" alt="NONE" width="255"> | <img src="./art/art_m_2.gif" alt="EDGE" width="255"> | <img src="./art/art_m_3.gif" alt="FULL (기본값)" width="255"> |

### 속성창과 편집

요소를 선택하고 트리거 하단의 패널 버튼을 누르세요. 속성창을 세로로 스크롤하면 ID, 크기, 거리, 여백, 패딩, 텍스트, 동작, 접근성 속성, 터치 영역, 스타일을 확인할 수 있습니다. 표시 항목은 요소에 따라 달라집니다.

- **Android View**에서 `Edit`을 누르면 여백과 패딩을 수정할 수 있습니다. 텍스트가 있는 경우 내용, 글자 크기, 색상도 편집할 수 있습니다. `Apply`로 적용하거나 `Cancel`로 취소합니다.
- **Compose** 요소는 헤더에 Compose 아이콘이 표시되며 조회만 가능합니다.
- 속성창 배율은 `0.8f`부터 `1.2f`까지 조절할 수 있습니다. 기본값은 `1.0f`입니다.

| 단위 전환과 속성 조회 | 텍스트 편집 | 속성창 배율 |
| :---: | :---: | :---: |
| <img src="./art/art_m_4.gif" alt="단위 전환과 속성 조회" width="255"> | <img src="./art/art_m_5.gif" alt="텍스트 편집" width="255"> | <img src="./art/art_m_6.gif" alt="속성창 배율" width="255"> |

### 설정/토글 API

다음 API를 통해 런타임에서 동작을 제어할 수 있습니다.

- **상대 가이드 스타일**
  ```kotlin
  Inspector.setRelativeGuideStyle(RelativeGuideStyle.EDGE)
  val style = Inspector.getRelativeGuideStyle()
  ```

- **트리 탐색 방식**
  ```kotlin
  Inspector.setTraverseType(TraverseType.HIERARCHICAL)
  Inspector.setTraverseType(TraverseType.DFS)
  ```

- **단위 표시 방식**
  ```kotlin
  Inspector.setUnitMode(UnitMode.DP)
  Inspector.setUnitMode(UnitMode.PX)
  ```

- **속성창**
  ```kotlin
  Inspector.enableDetailsView(true)
  Inspector.enableDetailsView(false)
  Inspector.setDetailsViewUiScale(1.0f)
  ```

---

## 다운로드

Maven Central을 통해 다음 의존성을 추가하세요:

```kotlin
dependencies {
  debugImplementation("io.github.uhufor:inspector-runtime:latest.release")
  releaseImplementation("io.github.uhufor:inspector-noop:latest.release")
}
```

---

## 예제 코드

```kotlin
class InspectorApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        // 사용 전 설치가 필요합니다
        Inspector.install(this)
        // 기본 제공되는 플로팅 버튼을 사용하려는 경우 (선택)
        Inspector.showFloatingTrigger()
    }
}

// 검사 기능을 수동으로 제어하고 싶을 경우
class InspectorActivity : Activity() {
    fun enableInspection() {
        Inspector.enableInspection()
    }

    fun disableInspection() {
        Inspector.disableInspection()
    }
}
```

---

## 라이선스

```
Copyright [2025] [uhufor (김해중)]

Licensed under the Apache License, Version 2.0 (the "License");
you may not use this file except in compliance with the License.
You may obtain a copy of the License at

    http://www.apache.org/licenses/LICENSE-2.0

Unless required by applicable law or agreed to in writing, software
distributed under the License is distributed on an "AS IS" BASIS,
WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
See the License for the specific language governing permissions and
limitations under the License.
```
