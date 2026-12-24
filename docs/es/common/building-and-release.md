# Compilación y release

*[English version](../../en/common/building-and-release.md) · [Todas las páginas](../README.md)*

## Requisitos

- **JDK 17** para el juego y **JDK 21** para Gradle. `./gradlew` los encuentra solo.
- Todo lo demás (Minecraft, Fabric, librerías, los mods solo de desarrollo) lo descarga la
  compilación.
- Python 3 para las [herramientas](tools.md), solo al cambiar contenido generado.

## Tareas de Gradle

| Tarea | Qué hace |
|---|---|
| `./gradlew build` | Compila, ejecuta los tests unitarios, crea el jar en `build/libs/` |
| `./gradlew test` | Solo los tests unitarios |
| `./gradlew build -PtestBuild` | Un jar de pruebas (el que hace el CI): lleva activados los comandos de depuración (`/everytunnel ...`, `/et ...`) (`DevWorlds.commands`); sin trucos, Abrir en LAN con trucos activados para usarlos. Lleva también el menú de pruebas del Capítulo 2 (F8: botones para ir a un nivel, saltar adelante y dar objetos de supervivencia; `chapter2.client.Ch2HackMenuScreen`). Una release se compila sin él |
| `./gradlew runClient` | El juego, en el menú principal |
| `./gradlew runClientMapWorld` | Directo a `noname_complex` (quick play). Falla enseguida si falta el mundo o su datapack |
| `./gradlew runClientDevWorld` | Directo a `dev_flat`, el mundo plano de pruebas |
| `./gradlew everytunnerBuild` | El jar de release: `build/libs/everytunnel-<version>.jar` |
| `./gradlew runDatagen` | Generación de datos de Fabric (sin proveedores; los recursos salen de las herramientas Python) |

Las ejecuciones de desarrollo viven en `run/` (no está en git) y siempre entran como `Dev`,
así que los mundos conservan al jugador. También cargan los mods recomendados (Sound Physics
Remastered, Sodium, Iris, Indium) y LambDynamicLights. El classpath de ejecución fija LWJGL
en 3.3.1, porque Sodium 0.5 rechaza la 3.3.2 que trae Loom.

## Mundos de desarrollo

Los dos hay que crearlos una vez, a mano: `./gradlew runClient` y luego un mundo
**Superplano** con **comandos permitidos**, llamado exactamente:

- `noname_complex`, el mapa. Después ejecuta `python3 tools/map/common/map_generator.py` para
  instalar los niveles. El mod los reconstruye cada vez que se abre el mundo.
- `dev_flat`, para pruebas. Copia `examples/dev_flat_datapack/every_tunnel_levels` en
  `run/saves/dev_flat/datapacks/`. Su `level_2` tiene un punto de aparición del Pale man.

**Empezar siempre desde el mismo punto** (`platform.DevWorlds`, solo en desarrollo): abre el
mundo, ponte donde quieras empezar, ejecuta `/everytunnel devworld save` y sal. El mundo se
copia en `run/dev_templates/`, y cada arranque del cliente de desarrollo lo restaura antes
de abrirlo. `/everytunnel devworld forget` lo desactiva.

**Un PC nuevo:** instala JDK 17 y 21; `./gradlew runClient` y crea `noname_complex` como
arriba; `python3 tools/map/common/map_generator.py`; `./gradlew runClientMapWorld`.

## El jar de release

`./gradlew everytunnerBuild` → `build/libs/everytunnel-<version>.jar` (unos 26 MB). Un solo jar
con todo menos Fabric Loader, LambDynamicLights y Cardinal Components:

| Dentro | Cómo |
|---|---|
| El mod | `remapJar` |
| Fabric API, Fabric Language Kotlin, GeckoLib | jar-in-jar (`include`); Fabric Loader usa una copia más nueva si el jugador tiene una |
| El mundo del mapa | `packMapWorld` comprime `run/saves/noname_complex` en `every_tunnel/world/noname_complex.zip`. Sin ese mundo (el CI, un clon nuevo), `python3 tools/map/common/world_template.py` lo crea desde `tools/map/common/world_template/` (su `level.dat`: Superflat, sin jugador; `--from <level.dat>` lo rehace) y luego `map_generator.py` instala sus niveles; no lleva regiones, el mod construye los niveles al abrirlo. El CI (`.github/workflows/build.yml`) hace ambas cosas |
| La guía del jugador | `copyGuide` copia `docs/<idioma>/guide/*.md` en `assets/every_tunnel/guide/<idioma>/` |
| `LICENSE.txt`, `CREDITS.md` | Renombrados con el nombre del mod; el crédito CC BY tiene que viajar con el mod, y los créditos listan las librerías incluidas |

`packMapWorld` deja fuera lo que pertenece a quien jugó el mundo: `playerdata/`, `stats/`,
`advancements/`, `session.lock`, `level.dat_old`, el estado guardado del mod
(`data/every_tunnel_*`), `data/chunks.dat` (chunks forzados), los mobs y objetos guardados
(`entities/`: sin el registro del mod de que ya lo generó, un Observer empaquetado sería un
segundo) y los archivos sueltos en `datapacks/`. Empaqueta el mundo tal como
está **en ese momento**, así que construye el mapa antes (y vacía los Niveles 1 y 2 del Chapter 2 con `/et ch2 l1 unbuild` y `/et ch2 l2 unbuild`: sus archivos de región viajarían en el zip; el Nivel 3 aún no tiene `unbuild`, así que no entres en él en el mundo que vayas a empaquetar). Sin ese mundo (un clon nuevo del
repositorio), el jar simplemente no lleva mapa.

No van dentro, por licencias:

- **LambDynamicLights**, obligatorio (`depends`): desde la 3.0 usa la Lambda License, que no
  permite compartir su jar sin permiso por escrito del autor. Lo instala el jugador; sin él,
  Fabric Loader se para al arrancar y lo nombra. (La 0.1.0 y la 0.2.0 llevaban la 4.4.0
  dentro; la 2.3.2, MIT, tiene otra API.)
- **Cardinal Components**, obligatorio (`depends`): es MIT, así que podría ir dentro, pero se
  deja fuera por decisión propia y lo instala el jugador. El mod compila contra dos módulos
  (base y entity); en Modrinth vienen como un solo archivo.
- Sodium, Iris, Indium, Sound Physics Remastered, en `recommends` en `fabric.mod.json`.

### Lo que hace un jugador

1. Instalar Fabric Loader 0.19.5 o más nuevo para Minecraft 1.20.1.
2. Poner `everytunnel-<version>.jar`, LambDynamicLights (4.4.0 o más nuevo) y Cardinal Components (5.2.3 o más nuevo) en `mods/`.
3. Opcional: Sodium + Iris + Indium y un shader pack Complementary, y Sound Physics
   Remastered.
4. Arrancar el juego: el menú abre en el Capítulo 1, así que pulsar NEW GAME. SELECT CHAPTER cambia al Capítulo 2, que está bloqueado hasta acabar el Capítulo 1.

En el primer arranque `client.MapWorldInstaller` desempaqueta el mundo en
`saves/noname_complex`, quita el jugador guardado y lo pone en Supervivencia. Una versión
posterior del mod solo sustituye los datapacks y el `resources.zip` del mundo.

## Publicar en CurseForge

[`CURSEFORGE.md`](../../../CURSEFORGE.md), en la raíz del repositorio, es la descripción del
proyecto tal como la ven los jugadores. Para actualizarla en CurseForge, abre el archivo en
GitHub, usa **Copy raw file** y pégalo en el editor de la descripción en modo **Markdown**.
Enlaza a GitHub con URLs completas, porque allí no funcionan los enlaces relativos; su cabecera y los títulos de sección son imágenes
(`docs/media/curseforge_*.png`, de `tools/gui/common/curseforge_banners.py`) que se ven cuando están en `main`.

Al subir:

| Campo | Valor |
|---|---|
| Summary (la línea bajo el nombre) | `You are the new night-shift security guard of the Noname Complex, an abandoned underground facility. Two complete chapters of psychological horror, where sound is the game.` |
| Icono del proyecto | `docs/media/logo.png` (512×512) |
| Versión del juego | 1.20.1 |
| Mod loader | Fabric |
| Java | 17 |
| Relations: Required Dependency | LambDynamicLights, Cardinal Components |
| Relations: Embedded Library | Fabric API, Fabric Language Kotlin, GeckoLib (van dentro del jar) |
| Relations: Optional Dependency | Sound Physics Remastered, Sodium, Iris, Indium |
| Licencia | All Rights Reserved. El crédito CC BY 4.0 de la música debe seguir en la descripción |
| Source | https://github.com/Daio7771/EveryTunnelMod |
| Issues | https://github.com/Daio7771/EveryTunnelMod/issues |
| Archivo | El jar de release (`everytunnerBuild`), nombre visible `Every Tunnel Beta v<número>` (p. ej. `Every Tunnel Beta v2.1`), tipo **Beta** (ver abajo) |
| Changelog del archivo | Qué cambió en esta versión, para jugadores |

El mismo jar va a las [Releases](https://github.com/Daio7771/EveryTunnelMod/releases) del
repositorio, a las que enlazan `README.md` e `INSTALL.md`.

## Versiones

Todas en `gradle.properties`:

| Componente | Versión |
|---|---|
| Minecraft / Yarn | 1.20.1 / 1.20.1+build.10 |
| Fabric Loader | 0.19.5 |
| Fabric API | 0.92.12+1.20.1 |
| Fabric Language Kotlin | 1.14.2+kotlin.2.4.21 |
| GeckoLib | 4.8.4 |
| LambDynamicLights | 4.4.0+1.20.1 |
| Cardinal Components | 5.2.3 |
| Sound Physics Remastered (desarrollo) | fabric-1.20.1-1.5.1 |
| Sodium / Iris / Indium (desarrollo) | 0.5.13 / 1.7.6 / 1.0.36 |
| Versión del mod | `mod_version` (2.1-beta; el menú principal muestra "v2.1-beta": la línea es `menu.every_tunnel.version`, que recibe la versión) |

## Preguntas abiertas del release

Decidido: el registro `[playtest]` sigue activo (ayuda con los issues de GitHub), y los shader
packs recomendados son Complementary Reimagined, Bliss Shaders y Photon Shaders (probados),
aunque cualquier shader pack funciona.

Tipo de release en CurseForge: la 2.1-beta (los dos capítulos completos) es **Beta**; pasar a **Release** cuando un jar haya pasado una prueba en instancia limpia (una instancia nueva
del launcher con solo LambDynamicLights y Cardinal Components) y hayan vuelto los logs de unos
cuantos jugadores sin errores del mod. También abierto: el aviso del resource pack del mundo, y
si el jar aún necesita las regiones preconstruidas (el mapa se reconstruye al abrir de todos
modos).
