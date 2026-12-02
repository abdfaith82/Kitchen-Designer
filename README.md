# Kitchen Designer

A native Android app (Kotlin, Jetpack Compose) for planning a kitchen: set the room size, place cabinets and appliances on a floor plan, pick finishes, see a simple 3D-style preview, and get a rough cost estimate. English and Arabic (right-to-left), metric and imperial units, light and dark theme.

**Status:** the 3D preview was written without being run on a device or emulator. The only check is the GitHub Actions debug build, which compiles the app and packages the APK. Nothing about the 3D view has been seen on a real screen yet, so expect visual and runtime problems on first run.

**Device needs for the 3D view:** a device with OpenGL ES 3.0 or later, or Vulkan. Devices without either show a message and the Finishes and Plan tabs still work.

## Features

- Room size in metres or feet (stored internally in millimetres)
- 2D floor plan: drag items, snap to 50 mm, rotate, delete
- Catalog: base, wall and tall cabinets, sink, stove, dishwasher, fridge, island, with sizes and placeholder prices
- Finishes: cabinet, countertop, floor and wall colours, shown live in the 3D preview
- 3D preview with Google Filament 1.81.0 (PBR renderer), built from the plan:
  - Procedural geometry: cabinets with doors and handles, countertops, island, sink, hob and hood, oven, dishwasher, fridge, walls, floor and a window. The room is a cutaway with no front walls or ceiling.
  - Procedural materials: generated noise textures for paint, wood, stone, tile and concrete, with metal, black gloss and glass values. No copyrighted images or 3D models are used.
  - Sun light with shadows and image-based ambient light; day and night modes (night adds pendant lights over the islands)
  - Orbit camera (drag to turn, pinch to zoom) and walk camera (move buttons, drag to look)
  - Save image: captures the view to a PNG and opens the share sheet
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
- The 3D preview is approximate. Textures are generated maths, not scanned or photographed materials. Lighting values and material numbers were set by hand and have not been checked against real kitchens or on a device.
- Appliances and cabinets are simple boxes with panels and handles, not product models.
- The walk camera does not stop at furniture; it only stays inside the room walls.
- Glass is a flat coloured pane, not a transparent material.
- The app has not been run on a device or emulator. Please report anything that looks wrong or fails to open.
- Items can overlap; there is no collision check beyond keeping items inside the room.
- The catalog is fixed in code. You cannot add your own items yet.
- Project files are stored only on the device.

## Roadmap

- Device testing and tuning of the 3D view (lighting, materials, camera limits)
- Collision checks for the walk camera
- Real supplier prices and regional price lists
- Licensed texture images for finishes
- Wall-mounted and corner-unit rules, and checks for overlaps
- Export of the plan and cost to PDF
- Automated tests for the UI

## Licence

MIT. See [LICENSE](LICENSE).
