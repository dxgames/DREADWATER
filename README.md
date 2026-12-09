# DREADWATER (Android)

Reescritura nativa para **Android (Kotlin + Jetpack Compose / Material 3)** del juego naval pixel-art **DREADWATER (beta 0.7.0)** de **DX GAMES**.

## Características principales

- **Mundo abierto por explorar:** 21 puertos, islas del tesoro, arrecifes rocosos, naufragios y gaviotas en un océano infinito simulado a 60 Hz.
- **Combate naval y jefes:** Duelos y escaramuzas en altamar contra barcos pequeños, medianos, grandes, El Cazador, el Barco Fantasma y el Kraken de 2 fases con mecánica de forcejeo.
- **Misiones y robo pirata:** Contratos de cargamento, cacería, rescate de botín y pasajeros, con opción de robar la mercancía y enfrentar recompensas de represalia.
- **Taberna y minijuegos:**
  - **Dado Mentiroso (1 vs 1):** Apuestas de oro o ron, dados con comodines ★ y rumores secretos.
  - **La Quilla Baja (3 jugadores):** Juego de cartas táctico con apuestas y cartas especiales (Misterio, Calavera, Brújula).
- **Astillero y estilos de barco:** Mejoras progresivas de velas, casco, cañones, navajas de proa, resistencia, cañones de proa/popa, kits de reparación y 13 estilos coleccionables.
- **Clima dinámico y ciclo día/noche:** Tormentas de 3 zonas y Noches de Ultratumba con efectos visuales y sonoros nativos (`MediaPlayer`, `SoundPool` y síntesis PCM).
- **Persistencia local:** Guardado automático en `SharedPreferences` al descansar en puerto o tras eventos clave.

## Estructura del proyecto Android

- `app/src/main/java/com/example/MainActivity.kt` — Punto de entrada Compose (`enableEdgeToEdge`) y manejo del ciclo de vida.
- `app/src/main/java/com/example/game/` — Motor naval (`WorldSimulation`), controladores de puerto y taberna (`PortMissionController`, `TavernMinigamesController`) y `DreadwaterViewModel`.
- `app/src/main/java/com/example/ui/` — Renderizado del océano y minimapa en Canvas, HUD táctil, mapa interactivo, puerto y mesas de taberna.
- `app/src/main/java/com/example/assets/` y `audio/` — Carga de sprites pixel-art y motor de audio/vibración.
- `app/src/main/assets/` — Sprites, skins, UI y pistas de audio originales del proyecto.
