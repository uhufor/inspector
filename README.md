# UI Inspector

**English** · [한국어](README.ko.md)

**UI Inspector** is a debugging overlay library for <u>Android</u> that allows developers to visually
inspect layout elements during development.

This project is inspired by the UI inspection (measurement) function of the now-<u>defunct</u> **Window VQA** app.

Use `inspector-runtime` for debug builds and `inspector-noop` for release builds to keep the inspection UI out of your release app.

| Element size | Relative distance | View properties | Compose properties |
| :---: | :---: | :---: | :---: |
| <img src="./art/art_0.png" alt="Element size" width="190"> | <img src="./art/art_1.png" alt="Relative distance" width="190"> | <img src="./art/art_2.png" alt="View properties" width="190"> | <img src="./art/art_3.png" alt="Compose properties" width="190"> |

---

## Features

### Floating trigger

| Control | Tap to |
| :--- | :--- |
| Cursor (top) | Turn inspection on or off. |
| DP / PX (middle) | Switch units. The bar on the left marks the active unit. |
| Panel (bottom) | Show or hide Properties for the selected element. |

Drag the trigger and release it to snap to the nearest side at the same height. When you show the trigger again in the same app process, it returns to its last position.

To stop inspection and hide the trigger, drag it to the **×** at the bottom of the screen and release when the target turns red. Call `Inspector.showFloatingTrigger()` to bring it back.

<img src="./art/floating-trigger.gif" alt="Snap the trigger to the right edge, then drag it to the × to dismiss it" width="300">

### Standard Inspection Mode

- When enabled, all selectable UI elements are highlighted with outlines.
- Tapping an element displays:
    - The element’s **width and height**
    - Its **distance from the immediate parent view** (top, bottom, left, right)
    - All data is shown as an overlay on the screen.

### Accessibility and touch targets

Select a Compose element or Android View, tap the bottom button on the trigger, and scroll through **Properties**.

- **Accessibility** shows the role (`Role`), content description (`Desc.`), enabled state (`Enabled`), and whether the element can receive input focus (`Focusable`).
- **Touch Target** compares the layout size (`Layout`) with the touch bounds reported by the framework (`Touch`). In standard mode, a dashed cyan outline marks an expanded touch target. Tap inside the original layout to select the element.

For example, a 24 × 24 dp Compose button can have a 48 × 48 dp touch target and pass the size check. `Minimum` is the configured Compose minimum. A larger button can exceed it. The **48dp test** always uses 48 × 48 dp, even when displaying pixels.

<img src="./art/touch-target.png" alt="A dashed cyan outline marks the 48 × 48 dp touch target of a 24 × 24 dp Compose button. Properties shows its accessibility details and a Pass result." width="680">

| Result | Meaning |
| :--- | :--- |
| `Pass` | Both touch dimensions are at least 48 dp. |
| `Warning` | Width or height is below 48 dp. |
| `Unknown` | The target cannot be assessed reliably, for example because targets overlap or a parent delegates touches. |
| `N/A` | The element is disabled or exposes neither a click nor a long-click action. |

On Android 10 (API 29) and later, `Parent TD` shows the size of the parent View’s single reported `TouchDelegate` region. The inspector cannot confirm which child receives those touches, so the result remains `Unknown`.

The check covers size only. To verify actual touch handling, open **Touch** in the sample app, turn inspection off, and tap just outside a square. Check `Taps` and `Last` to see which element received the tap.

### Relative Inspection Mode

1. Long-press an element to set it as the reference.
2. Tap another element to measure the distance between them. Zero distances are omitted.
3. Long-press the reference again to return to standard inspection.

### View System Compatibility

- Supports both:
    - Traditional `XML`-based UI trees
    - `Jetpack Compose` UI trees

---

## Compose Constraints

Since **SemanticsNode** is used for UI element extraction in **Compose**, any node that does not generate semantics during declaration will not be selectable. In such cases, make sure semantics are generated, as shown in the code below:

```kotlin
@Composable
fun Profile(profile: Profile, modifier: Modifier) {
  Box(
    modifier = Modifier
      .clearAndSetSemantics {} // or .semantics {}
      .size(100.dp)
  ) {
      Image(
        painter = painterResource(id = R.drawable.ic_profile_placeholder),
        contentDescription = "profile holder", // Option 1
        modifier = Modifier
          // or .clearAndSetSemantics {}       // Option 2
          // or .semantics {}                  // Option 3
          .fillMaxSize(),
        contentScale = ContentScale.Crop
      )
  }
}
```

---

## Permissions

This library requires the **“Draw over other apps”** permission to display the overlay UI.

Add this permission under `<manifest>` in your app’s `src/debug/AndroidManifest.xml`.

```xml
<uses-permission android:name="android.permission.SYSTEM_ALERT_WINDOW" />
```

After installation, allow **Display over other apps** for your app in Android settings before calling `Inspector.install(context)`.

---

## Additional features

### Swipe Gesture Navigation

If an element is hard to tap, select a nearby element and swipe on the inspection overlay. If there is no target in that direction, the selection stays put.

| Swipe | DFS (default) | Hierarchical (`HIERARCHICAL`) |
| :--- | :--- | :--- |
| ↑ Up | Parent | Parent |
| ↓ Down | First child | First child |
| ← Left | Previous element in DFS preorder | Previous sibling |
| → Right | Next element in DFS preorder | Next sibling |

**Swipe right once with Card selected.** DFS selects **Title**, the first child. Hierarchical navigation selects **Button**, the next sibling.

![Right swipe from Card selects Title in DFS and Button in hierarchical mode](./art/swipe-navigation.svg)

In the sample app, repeated right swipes in DFS move from the button row to XML UI, COMPOSE UI, then the next row.

<img src="./art/art_m_0.gif" alt="DFS selecting a row and its buttons in order" width="470">

### Relative Guide Styles (NONE/EDGE/FULL)

In Relative inspection mode, you can control how guide lines are rendered via a style.

- **NONE**
  - Only distance lines, arrows, and labels are shown.
- **EDGE**
  - Short edge guides are drawn on the nearest faces of the two elements, along with distance lines and labels.
  - If the gap is too narrow, edge guides may be omitted.
- **FULL**
  - Linear guide lines visualize the relationship between the two elements.
  - When the elements are completely separated, the primary guide extends only to the nearest face of the secondary, while the secondary spans the full outer extent.
  - If there is overlap on any axis, both guides are clamped to the overlapping projection or nearest faces.
  - If one element is fully contained within the other, the inner element’s guide lines extend to the outer element’s faces.

| NONE | EDGE | FULL (default) |
| :---: | :---: | :---: |
| <img src="./art/art_m_1.gif" alt="NONE" width="255"> | <img src="./art/art_m_2.gif" alt="EDGE" width="255"> | <img src="./art/art_m_3.gif" alt="FULL (default)" width="255"> |

### Properties and editing

Select an element and tap the bottom button on the trigger. Scroll through Properties to inspect its ID, size, distances, margins, padding, text, actions, accessibility properties, touch targets, and styles. Available fields depend on the element.

- **Android Views** support editing margins and padding. For text elements, you can also change the content, font size, and color. Tap `Edit`, then `Apply` or `Cancel`.
- **Compose** elements show a Compose icon in the header and are read-only.
- The panel scale ranges from `0.8f` to `1.2f` and defaults to `1.0f`.

| Units and properties | Text editing | Panel scale |
| :---: | :---: | :---: |
| <img src="./art/art_m_4.gif" alt="Units and properties" width="255"> | <img src="./art/art_m_5.gif" alt="Text editing" width="255"> | <img src="./art/art_m_6.gif" alt="Panel scale" width="255"> |

### Settings / Toggle APIs

You can control behavior at runtime via the following APIs.

- **Relative Guide Style**
  ```kotlin
  Inspector.setRelativeGuideStyle(RelativeGuideStyle.EDGE)
  val style = Inspector.getRelativeGuideStyle()
  ```
- **Traverse Type**
  ```kotlin
  Inspector.setTraverseType(TraverseType.HIERARCHICAL)
  Inspector.setTraverseType(TraverseType.DFS)
  ```
- **Unit Mode**
  ```kotlin
  Inspector.setUnitMode(UnitMode.DP)
  Inspector.setUnitMode(UnitMode.PX)
  ```
- **Properties panel**
  ```kotlin
  Inspector.enableDetailsView(true)
  Inspector.enableDetailsView(false)
  Inspector.setDetailsViewUiScale(1.0f)
  ```

---

## Download

Add the following dependencies from Maven Central:

```kotlin
dependencies {
  debugImplementation("io.github.uhufor:inspector-runtime:latest.release")
  releaseImplementation("io.github.uhufor:inspector-noop:latest.release")
}
```

## Example

```kotlin
class InspectorApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        // Install before using
        Inspector.install(this)
        // To use the default floating control button (Option)
        Inspector.showFloatingTrigger()
    }
}

// For manual control of inspection
class InspectorActivity : Activity() {
    fun enableInspection() {
        Inspector.enableInspection()
    }

    fun disableInspection() {
        Inspector.disableInspection()
    }
}
```

## License

```
Copyright [2025] [uhufor (Hae Jung, Kim)]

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
