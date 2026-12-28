# Frosted Background View

[![Maven Central](https://img.shields.io/maven-central/v/com.alimuzaffar.lib/frostedbackground?label=Maven%20Central)](https://central.sonatype.com/artifact/com.alimuzaffar.lib/frostedbackground)

A frosted glass background that blurs and tints whatever is behind it, for Jetpack Compose and for
XML layouts. Use it for toolbars, cards or panels on top of pictures and scrolling content.

<img src="docs/demo.gif" width="260" alt="A frosted toolbar over scrolling content, then frosted cards over a picture while the blur and the tint color change" />

- Set how far it is blurred, the color and strength of the tint, and the corners. All of them can be
  changed or animated at any time.
- Follows content that scrolls or moves behind it, in the same frame.
- Blurs on the GPU on Android 12 and later, and in a small bitmap on older versions.
- Does nothing at all while nothing changes.
- Works on Android 6.0 (API 23) and later.

How the first version worked is described in
[Android Devs, make your Toolbar and View backgrounds frosty](https://medium.com/@ali.muzaffar/the-blurry-frosted-background-is-a-common-pattern-on-ios-where-they-have-simply-controls-to-cbd0c5843e5f#.pe00mb57s).

## Setup

Add the one that fits your app:

```kotlin
dependencies {
    // For Jetpack Compose
    implementation("com.alimuzaffar.lib:frostedbackground-compose:1.0.1")

    // Or for XML layouts
    implementation("com.alimuzaffar.lib:frostedbackground:1.0.1")
}
```

You do not need to `exclude` anything. The library for XML layouts only needs the Kotlin standard
library, the one for Compose also needs Compose UI. Neither is part of these libraries, they are
only listed as dependencies. Gradle adds a single copy of each to your app, in the newest version
that anything in the app asks for.

## Compose

Mark what is behind as the source, and put the frosted content on top of it:

```kotlin
val state = rememberFrostedBackgroundState()

Box {
    LazyColumn(Modifier.frostedSource(state)) { /* ... */ }
    Row(
        Modifier
            .fillMaxWidth()
            .frostedBackground(state, blurRadius = 12.dp, shape = RoundedCornerShape(8.dp)),
    ) { /* ... */ }
}
```

| Parameter | | Default |
| --- | --- | --- |
| `blurRadius` | how far to blur, `0.dp` for no blur | `6.dp` |
| `tint` | the color on top of the blur, its alpha is the strength | white at 20% |
| `shape` | the shape of the background | a rectangle |

The tint can be any color, written in hex as `Color(0x6600AAFF)`. The first two digits are the
strength, from `00` for no tint to `FF` for only the tint, and the others are red, green and blue.
For a string, such as from a server, use `Color("#6600AAFF".toColorInt())` from AndroidX Core.

Any number of frosted backgrounds can use one source. The source must be next to them, not around
them: inside its own source a frosted background only shows its tint. To frost something that is
frosted itself, put both in a `Box` that is the source of a second state, as the demo app does.

## XML

`FrostedBackgroundView` is a `FrameLayout`. It finds out by itself what is behind it.

```xml
<com.alimuzaffar.lib.widgets.FrostedBackgroundView
    android:layout_width="match_parent"
    android:layout_height="wrap_content"
    app:frostedBlurRadius="12dp"
    app:frostedCornerRadius="8dp"
    app:frostedTint="#6600AAFF">

    <!-- Drawn sharp, on top. -->
</com.alimuzaffar.lib.widgets.FrostedBackgroundView>
```

| Attribute | Property | | Default |
| --- | --- | --- | --- |
| `frostedBlurRadius` | `blurRadius` | how far to blur, `0dp` for no blur | `6dp` |
| `frostedTint` | `tint` | the color on top of the blur, its alpha is the strength | `#33FFFFFF` |
| `frostedCornerRadius` | `cornerRadius` | | `0dp` |

In code, set `view.tint = Color.parseColor("#6600AAFF")`, or `0x6600AAFF.toInt()`. The first two digits
are the strength. A white tint lightens and a black one darkens. The sizes are in pixels,
and all properties work with `ObjectAnimator`. Children are not cut off at the corners, set `clipToOutline = true` if they should be.

## How it works

Before a frame is drawn, the view draws what is behind it once more, into its own background: the
backgrounds of its parents, and the views that come before it in the drawing order. So it never draws
itself, and frosted views can overlap.

On Android 12 and later this only refers to what these views have drawn already, and the GPU blurs
it. On older versions it is drawn to a bitmap with a quarter of the width and height, that is blurred
on the CPU and used again for the next frame. If it turns out the same as before, nothing is drawn.

## Good to know

- Video and maps in a `SurfaceView` can not be blurred, because they are not drawn by the app. There
  only the tint shows. A `TextureView` does not work on Android 11 and older.
- Only content of the same window can be blurred. A dialog can not frost the screen below it.
- A `FrostedBackgroundView` does not see Compose content behind it. Use the Compose version there.
- What a parent draws in its own `onDraw` is left out, only its background is included.
- The blur of Android 11 and older is a little softer than on newer versions if the radius is less
  than about 2dp. It takes longer the larger the frosted area is.
- The blurred part is only as opaque as what is behind it.
- In Compose, two sources must not contain frosted backgrounds of each other.

## Upgrading from the old demo

This repository used to be `FrostyBackgroundTestApp`, a demo to copy code from. Replace the copied
code, such as `ImageHelper`, with the library. RenderScript and the support library are no longer
needed. The defaults look like the old demo.

## Building

`./gradlew :app:installDebug` installs the demo app, which shows the Compose and the XML version.
Tap the color next to its Tint slider to pick another one, or to type it as RGB or hex.

`./gradlew test` also saves pictures of the widgets to `build/frames` in `frostedbackground` and
`frostedbackground-compose`. `./gradlew publishToMavenLocal` publishes to your machine, and
`./gradlew publishToMavenCentral` to Maven Central, which needs
[credentials and a signing key](https://vanniktech.github.io/gradle-maven-publish-plugin/central/).

## More widgets

These share a Maven group and can be used together in one app.

- [AnimatedEditText](https://github.com/alphamu/AnimatedEditText): text fields that animate the text as you type.
- [PinEntryEditText](https://github.com/alphamu/PinEntryEditText): a field for PINs and one-time codes.
- [TickTock](https://github.com/alphamu/android-widget-ticktock): a ring that counts down or up.
- [FanMenu](https://github.com/alphamu/android-widget-fanmenu): a menu that opens like a fan.
- [ConnectPattern](https://github.com/alphamu/android-widget-connectpattern): dots to connect, like a lock screen pattern.
- [DotsProgressIndicator](https://github.com/alphamu/android-widget-dotsprogressindicator): bouncing dots that show that something is loading.

## License

Licensed under the [Apache License, Version 2.0](LICENSE).
