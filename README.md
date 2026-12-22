# LiquidGlass Launcher

Ultra-smooth, lightweight (`~109 KB`) Android **Liquid Glass UI** Launcher featuring real-time optical refraction, prismatic chromatic depth clock, animated monochrome glass icons, frosted widgets, water-drop animations, notifications, and a built-in depth lockscreen.

## Download APK
Download the latest signed installable APK directly here: **[Download LiquidGlass-Launcher.apk](https://github.com/nischaymagre28-commits/LiquidGlass-Prism-Launcher/raw/main/apk/LiquidGlass-Launcher.apk)** (`109 KB`).

> Supports **Android 8.0 (API 26)** through **Android 15/16 (API 35+)** · Signed with APK Signature Scheme V2 & V3.

## Features

- **Liquid Glass Optical Engine (`GlassRenderer.java`)**
  - Real-time convex lens magnification sampled from the exact wallpaper region behind each bubble
  - Thick outer refractive meniscus rim distortion & tilt-reactive rainbow chromatic aberration
  - Specular Fresnel highlights, adaptive edge contrast, customizable glass tint & frost blur
- **Tall Prismatic Depth Clock (`PrismaticClockRenderer.java`)**
  - Beveled transparent hollow crystal digits with rainbow dispersion edges & floating glass colon dots
  - 6 clock styles: Prismatic Tall, Frosted Bold, Liquid Outline, Neon Chromatic, Minimal Thin, Analog Floating
  - True depth layering (Split Depth / Behind Subject / In Front)
- **Animated Liquid Glass Icons (`AnimatedGlyphs.java`)**
  - Crisp white monochrome vector glyphs for 30+ popular apps (Phone, WhatsApp, Contacts, Messages, Photos, Maps, Camera, Chrome, Instagram, Calendar, ZArchiver, Calculator, Play Store, MX Player, PhonePe, Music, YouTube, Gemini, Telegram, Clock, and more)
  - Live dynamic micro-animations (ticking clock hands, live calendar date, rotating petals, twinkling star, bouncing music note, idle specular glint sweep, gyro tilt shimmer)
  - Automatic white monochrome silhouette extraction for any other installed app
- **Liquid Glass Widgets Page (`GlassWidgetRenderer.java`)**
  - Frosted blurred wallpaper backdrop with `+` customize button
  - Media / Notification Pill, Analog Glass Clock (sweeping red second hand), Calendar (month grid + year pill + today highlight), Battery & Storage Ring, Quick Toggles, Custom Note
- **Scrolling Effects & Water Drop Animations (`WaterFxEngine.java`)**
  - 8 page transitions: Liquid Glass Flow, Water Wave, 3D Depth Zoom, Cube Glass, Accordion, Parallax Slide, Card Stack, Classic Smooth
  - Concentric refractive water-drop touch ripples, elastic edge overscroll, optional ambient raindrops
- **Liquid Glass Notifications & Control Center (`LiquidNotificationService.java`)**
  - Floating Heads-Up Glass Banner, swipe-down frosted Notification Center & quick controls, app icon notification badges & counts, built-in Test Notification button
- **Depth Wallpaper Studio & Brush Mask Editor (`WallpaperEngine.java`, `MaskEditorActivity.java`)**
  - 5 built-in layered depth presets (Blossom Garden, Alpine Depth, Aurora Peaks, Golden Horizon, Crystal Wave)
  - Custom gallery photo support with Auto Subject Matting, Horizon Depth Split, and Interactive Brush Mask Editor
  - 3D gyroscope parallax
- **Built-in Depth Lockscreen (`DepthLockscreenView.java`)**
  - Behind-subject prismatic clock, date & battery glass pill, notification stack, flashlight/camera bubbles, water-drop swipe-to-unlock, optional 4-digit Glass PIN keypad
- **65+ Customization Settings (`SettingsActivity.java`)**
  - 11 sections covering Glass Optics, Icons & Grid, Depth Clock, Depth Wallpaper, Scrolling & Water Drops, Widgets & Dock, Notifications, Depth Lockscreen, Gestures, Performance/Lag-Fix (`Auto 120Hz` / `60Hz` / `30Hz`), and JSON Backup/Reset

## Build from Source

Requires Android SDK (`build-tools;35.0.0`, `platforms;android-35`) and JDK 11+.

```bash
./build.sh
```

Outputs a signed APK at `/home/antigravity/LiquidGlass-Launcher.apk` (configurable in `build.sh`).

> **Note:** `build.sh` generates a local `liquidglass.jks` signing keystore if absent. The keystore is gitignored and never committed.

## Setup on Android
1. Install `LiquidGlass-Launcher.apk` (allow *Install unknown apps*).
2. Open the app → Long-press empty space → **Set as Default Launcher**.
3. Enable **Settings → Liquid Glass Notifications → Notification Access** for live alerts & the media pill.
4. For custom portrait depth effect: **Settings → Pick Custom Depth Photo → Open Depth Mask Brush Editor**.
