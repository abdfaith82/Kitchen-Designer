# Kitchen Designer

A native Android app (Kotlin, Jetpack Compose) for planning a kitchen: set the room size, place cabinets and appliances on a floor plan, pick finishes, see a simple 3D-style preview, and get a rough cost estimate. English and Arabic (right-to-left), metric and imperial units, light and dark theme.

**Status:** this project was written without being compiled or run on a device. The only check so far is the GitHub Actions build. Expect to fix small build errors on first open.

## Features

- Room size in metres or feet (stored internally in millimetres)
- 2D floor plan: drag items, snap to 50 mm, rotate, delete
- Catalog: base, wall and tall cabinets, sink, stove, dishwasher, fridge, island, with sizes and placeholder prices
- Finishes: cabinet, countertop, floor and wall colours
- Simplified isometric preview drawn with Compose Canvas
- Cost estimate with currency selection and an exchange rate you enter yourself
- Save and open projects on the device (stored as JSON in app storage)

## Build with Android Studio

1. Install Android Studio (Ladybug or newer) with the Android SDK for API 35.
2. Open the `Kitchen-Designer` folder (File, Open).
3. Let Gradle sync. Android Studio will download the dependencies.
4. Press Run to install the app on an emulator or a phone with developer mode on.

To build an APK from the command line, install Gradle 8.9 and run `gradle :app:assembleDebug`.

**Gradle wrapper note:** the repository does not include `gradlew` or `gradle-wrapper.jar`, because they could not be generated in the environment this project was written in. To add them once, run `gradle wrapper --gradle-version 8.9` in the project folder and commit the generated files. Android Studio also offers to create the wrapper when it opens the project.

## Simplifications

- Prices and the cost per square metre are placeholder numbers, not supplier prices.
- The preview is flat-coloured boxes, not a realistic render. No textures, lighting or real product models.
- Items can overlap; there is no collision check beyond keeping items inside the room.
- The catalog is fixed in code. You cannot add your own items yet.
- Project files are stored only on the device.

## Roadmap

- Realistic rendering of materials and lighting (the main future work)
- Real supplier prices and regional price lists
- Texture images for finishes
- Wall-mounted and corner-unit rules, and checks for overlaps
- Export of the plan and cost to PDF
- Automated tests for the UI

## Licence

MIT. See [LICENSE](LICENSE).
