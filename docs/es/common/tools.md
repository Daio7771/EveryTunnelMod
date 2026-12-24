# Herramientas Python

*[English version](../../en/common/tools.md) · [Todas las páginas](../README.md)*

Casi todo el contenido lo generan scripts Python en `tools/`, así que se puede rehacer desde
parámetros. Todos usan semilla: los mismos parámetros siempre dan el mismo resultado.

## Disposición

Cada área de `tools/` (`blocks`, `entity`, `film`, `gui`, `map`, `prologue`, `sounds`) tiene hasta tres carpetas, como el código:
`common/` (lo que comparten todos los capítulos y las bibliotecas), `chapter1/` y `chapter2/` (`lang` tiene sus fuentes en `lang/src/<parte>/`).
Los scripts que necesitan módulos de otra área (`import langfiles`, `from garage import ...`) llaman a `toolpaths.use("lang", ...)`
(`tools/toolpaths.py`), que pone en `sys.path` todas las carpetas de esas áreas. Donde un script construye la salida de varias partes
(`blocks/common/generate.py`, `sounds/common/export.py`, `map/common/map_generator.py`), se queda en `common/` e importa los módulos de los capítulos.
Las vistas previas y la salida temporal van en `output/` u `out/` dentro de la carpeta de cada script (ignoradas por git).

## Preparación

- **Python 3 con Pillow** para todo.
- **Los sonidos** necesitan además **numpy**, **scipy** y la **libsndfile** del sistema (1.1
  o más nueva, para MP3). En Arch: `sudo pacman -S python-numpy python-scipy libsndfile`.
  Se usa el paquete `soundfile` si está instalado; si no, se llama a libsndfile
  directamente.
- **La música muestreada** (`music.menu.chapter_2`) necesita además el programa **FluidSynth**
  (`sudo pacman -S fluidsynth`) y sus muestras: ejecuta una vez
  `python3 -I tools/sounds/common/soundfonts/fetch.py` (unos 80 MB, CC0, no están en git). Sin ellos,
  `export.py` se detiene con un mensaje que lo dice.
- **Los periódicos del final** (`tools/gui/chapter2/news_art.py`) necesitan además **numpy**, **scipy** y **numba** (`pip install numba`).
  Tardan cerca de un minuto; `--draft` es una vista más rápida.
- **Los créditos del final** (`tools/gui/chapter2/credits_art.py`) traza los dibujos de tiza a partir de escenas de bloques con los modelos y skins del mod: sus trazos (`credits/ch2.json`) y sus imágenes de color (`textures/gui/ch2_credits/`).
- **La emisión del final** (`tools/gui/chapter2/origins_art.py <carpeta>`) recibe la carpeta con las capas del póster, que no está en el repositorio.
- **El logo** solo necesita Pillow y numpy: dibuja él mismo sus letras de tiza, sin fuente. Los
  PNG están en git.

Ejecuta cada herramienta **desde la raíz del repositorio**. Cada una escribe su resultado
real en `src/` (va a git) y las vistas previas en su propia carpeta `output/` (ignorada por
git).

| Herramienta | Escribe | Ejecútala tras cambiar... |
|---|---|---|
| `tools/map/common/map_generator.py` | Datapacks de los niveles, resource pack del mundo, lo instala en `run/saves/noname_complex`; la escena del menú en el mod | el mapa o la escena del menú |
| `tools/map/chapter2/ch2l1/generate.py` | El mapa del Nivel 1 del Chapter 2 a partir del dibujo del autor: `map.json` (el plan que construye el mod) y `anchors.json` (se instalan con `--install` en `data/every_tunnel/ch2/l1/`) y un dibujo desde arriba | la distribución, puertas, lámparas o lugares con nombre del nivel; véase [Chapter 2, Nivel 1](../chapter2/level-1.md#el-mapa) |
| `tools/map/chapter2/ch2l2/generate.py` | El mapa del Nivel 2 del Chapter 2 a partir de `tools/map/chapter2/ch2l2/layout.json` (espacios, aberturas, elementos, anclas, las etapas de la inundación, todo datos): lo comprueba (el recorrido andado, sin atajos, ningún sitio donde quedarse atrapado, la longitud de la sala de bombas, el agua contenida) y luego escribe `map.json`, `anchors.json` y `flood.json` (se instalan con `--install` en `data/every_tunnel/ch2/l2/`) y dibujos desde arriba, por altura y por estado del agua | cualquier cosa del mapa del nivel: editar `layout.json` y volver a ejecutarlo; véase [Chapter 2, Nivel 2](../chapter2/level-2.md#el-mapa) |
| `tools/map/chapter2/ch2l3/generate.py` | El mapa del Nivel 3 del Chapter 2 a partir de `tools/map/chapter2/ch2l3/layout.json` (F1: la geometría de El Archivo: recepción, despachos, Teatro, sala de los Pilares, Puerta Grande, un laberinto generado con semilla fija, ventilación y la zona blanca aparte: la Sala blanca, los siete garajes del Chapter 1 que `garages.py` construye con el generador de ese nivel, en zig-zag como el del Nivel 1 (cada nave va al revés que la anterior, unidas por un pasillo en extremos alternos) (limpios, y deformados desde el primer pasillo: las luces parpadean por `level.json`, estanterías sueltas desde el tercero, dianas desde el cuarto), y la sala final; los garajes 5, 6 y 7 reciben las anclas de F7.5c/F7.5d (la salida de los cazadores, el sitio del científico, la celda de la Guardia) y el 7 una ventana de cristal de 3x2 a una celda iluminada aparte; el último pasillo (`zone_chase`) recibe de `decor.py` los obstáculos de la persecución (estanterías y cajas caídas de un bloque que hay que saltar, con las anclas `chase_jump_<n>` para el aviso de salto de F8b, y pilas de dos de alto que hay que sortear); `decor.py` la amuebla, `maze.py` hace el laberinto): lo comprueba (cada ancla de pie, dentro de su zona y alcanzable andando desde el despertar, las salas blancas separadas del mapa principal, el camino del laberinto; sin solapar los demás niveles del capítulo) y escribe `map.json`, `anchors.json` y `level_preview.png` (el mapa desde arriba; los dos primeros se instalan con `--install` en `data/every_tunnel/ch2/l3/`) | cualquier cosa del mapa del nivel: editar `layout.json` y volver a ejecutarlo |
| `tools/blocks/common/generate.py` | Modelos de bloque y objeto, blockstates, texturas + mapas LabPBR, nombres, loot tables | un bloque del mod |
| `tools/blocks/chapter1/briefing.py` | La pizarra de seguridad del nivel 5 (la llama `generate.py`, que la corta en las texturas de los bloques): el corcho con dibujos a lápiz renderizados desde los modelos de las entidades y las fichas mecanografiadas, la placa SAFETY BRIEFING; sola, una vista previa | la pizarra |
| `tools/film/chapter1/film.py` | La película del Cinema: una grabación convertida en fotogramas de cine viejo | la película |
| `tools/film/chapter1/eye.py` | `film_eye/` | lo que muestra el Cinema durante el apagón: un ojo e INTRUDER DETECTED |
| `tools/entity/chapter2/observant_guard.py` | Observant Guard del Capítulo 2 Nivel 2: instala el modelo del usuario desde `tools/entity/chapter2/source/observant_guard/` (geo, textura y máscara de brillo, idle, walk y attack; la fuente, se edita en Blockbench) y escribe sus demás animaciones (chase, stunned, death, punch, point, chest, y `still`, una pose fija del primer fotograma del idle para el figurante de la ventana del Nivel 3) y una vista previa de las poses (sin huevo); comprueba que los puños nunca se acercan a menos de dos unidades en el golpe de pecho. GeckoLib gira un hueso sobre z al revés que una rotación normal del modelo de Blockbench (espeja x al hornearlo): la vista previa sigue a GeckoLib, así que en el brazo "izquierdo" (en +x) una z negativa lo abre hacia fuera | el Observant Guard |
| `tools/entity/chapter2/vibration_creature.py` | Criatura de vibraciones del Capítulo 2 Nivel 2: instala el modelo Stone Maw del usuario desde `tools/entity/chapter2/source/stone_maw/` (geo, textura, idle y walk; la fuente, se edita en Blockbench) y escribe sus demás animaciones (orient, stalk, charge, strike, recover, listen) y una vista previa de las poses (sin huevo) | la criatura de vibraciones |
| `tools/entity/common/pose.py` | (un módulo) Dónde están las esquinas de un modelo GeckoLib en cada momento de una animación: mantiene la animación sobre el suelo y mide el sitio que ocupa | los generadores del director del muelle y de Pale Man 14 |
| `tools/entity/common/pale_man.py` | Geometría, animaciones, textura y máscara de brillo del Pale man, modelo del huevo | el Pale man |
| `tools/entity/common/observer.py` | Geometría, animaciones y textura del Observer, modelo del huevo | el Observer |
| `tools/entity/common/hunter.py` | Geometría, animaciones, textura y máscara de brillo de los ojos de los Hunters | los Hunters del nivel 5 |
| `tools/entity/chapter1/subject.py` | Los cuerpos y pieles de los cuatro sujetos, una fase cada uno, de persona a Pale man, sedados y atados a una camilla vertical | los sujetos del nivel 5 |
| `tools/entity/chapter1/figure.py` | `textures/entity/lab_figure.png`: una silueta oscura con el formato del jugador | la figura que se ve desde el Lobby del nivel 5 |
| `tools/entity/chapter2/workers.py` | Las skins de los seis trabajadores en `textures/entity/npc/` (el compañero, los trabajadores A y B, tres caras genéricas: bata blanca, una tarjeta de un color cada uno; 64x64, brazos clásicos) la skin del jugador en el Chapter 2 (`textures/entity/new_hire.png`: el nuevo empleado, la misma bata sobre camisa y corbata oscuras, una tarjeta gris lisa) y una hoja de previews con la de Rowan, cuya skin es del autor y no se hace aquí | el aspecto de un trabajador; véase [Chapter 2, Nivel 1](../chapter2/level-1.md) |
| `tools/entity/common/distortion.py` | Geometría, animaciones, texturas y máscaras de brillo de la Distortion Cloud y el Junior (el ojo del Junior agrietándose en cuatro fases) | las Distortions del nivel 5 |
| `tools/entity/common/guard.py` | `textures/entity/guard.png` (la skin del uniforme) | el uniforme |
| `tools/entity/chapter1/dead_guard.py` | El guardia anterior: un cuerpo de jugador sentado contra una pared, la cabeza caída, con la skin del uniforme gastada (después de `guard.py`) | el Hideout del nivel 5 |
| `tools/entity/chapter2/scientist.py` | La geometría del científico (de pie, con bata blanca y la falda de la bata como una caja más), sus animaciones (quieto, trabajando en la mesa, temblando, enfermo, estirado) y dos texturas (sano, enfermo) | el prólogo del Chapter 2 |
| `tools/prologue/chapter2/menu_scene.py` | `menu/lab_scene.json`: el laboratorio del prólogo como escena del menú principal del Capítulo 2 (el plano de room.py, sin científico; la cámara a la deriva por la mesa) | la sala, o la cámara del menú |
| `tools/prologue/chapter2/room.py` | `cutscene/prologue_room.json`: el laboratorio del prólogo (rellenos, bloques, luces del techo, dónde están el científico y el jugador), que el mod construye al empezar la escena | la sala; véase [Sistema de cinemáticas](cinematic-system.md) |
| `tools/entity/chapter1/director.py` | La geometría del director (sentado, con la máscara de la película del Cinema en su propia placa), sus animaciones (respirar, gestos, quitarse la máscara, levantarse, señalar) y su textura | el director del nivel 5 |
| `tools/gui/common/hud_icons.py` | `hud_icons.png`, `vignette.png`, `detector_icons.png`, `turn_icon.png` | los iconos del HUD, el detector del nivel 5, el símbolo de girar del pasillo de entrada |
| `tools/gui/common/logo.py` | `logo_rest.png`, `logo_ever.png`, `logo_tunnel.png`, `logo_final.png`, `logo_chapter_2.png` (el logo en tiza, en capas, FINAL en el lugar de TUNNEL, y la línea del Chapter 2; `--write` los escribe, si no solo hace una vista previa) | el logo |
| `tools/gui/common/icon.py` | `docs/media/logo.png` y `assets/every_tunnel/icon.png` (el icono del proyecto y el del mod: el túnel en tiza con los colores invertidos, con el pincel de `logo.py`; `--write` los escribe) |
| `tools/gui/common/curseforge_banners.py` | `docs/media/curseforge_*.png` (la cabecera y las franjas de sección de `CURSEFORGE.md`, en tiza sobre una pizarra, con el pincel de `logo.py`; `--write` los escribe en `docs/media/`, si no solo hace una vista previa) | el aspecto de la página de CurseForge o el título de una sección |
| `tools/gui/common/flashlight_spot.py` | `flashlight_spot.png`, `flashlight_glow.png` | el foco sin shaders |
| `tools/gui/common/locker_view.py` | `locker_view.png` | la vista desde dentro de una taquilla |
| `tools/gui/chapter1/safe_dial.py` | `safe_dial.png` | el dial de las cajas fuertes de las Suites |
| `tools/gui/common/wall_font.py` | `wall_paint.png`, `wall_paint.json`, `wall_chalk.png`, `wall_chalk.json` | la fuente pintada de los mensajes en la pared, y su versión en tiza |
| `tools/gui/common/achievement_icons.py` | `achievement_icons.png` | los iconos de logro dibujados para el mod (placa, calavera, Pale man, pieza de puzle, candado, la máscara del director, bloqueado y los diez del Capítulo 2) |
| `tools/gui/chapter1/credits_art.py` | `textures/gui/credits/*.png`: los cuatro dibujos del autor de los créditos finales (`tools/gui/chapter1/credits/*.webp`), reducidos | los dibujos de los créditos |
| `tools/gui/chapter1/congrats_art.py` | `congrats_observer.png` | el pixel art de la ventana de felicitación, una hoja de 16 fotogramas (4 poses del brazo por 4 fases del vapor): el Observer con su café, echando vapor y dando sorbos |
| `tools/gui/common/guide_paper.py` | `guide_paper.png` (mosaico sin costuras), `guide_stains.png` | el papel de la guía |
| `tools/sounds/common/generate.py` | WAV de prueba y una página para escucharlos (`tools/sounds/common/out/index.html`) | un sonido, para oírlo |
| `tools/sounds/common/export.py` | Los `.ogg` y `sounds.json` en el mod | un sonido, para meterlo en el juego |
| `tools/sounds/chapter2/prologue_voices.py` | Las cuatro líneas del científico como Ogg en `tools/sounds/voice/` (de los MP3 del usuario, una sola ganancia para el grupo; la tercera cortada tras su última palabra, desde "WHAT'S HAPPENING" y toda la cuarta en tres capas: original, grave y aguda; los fragmentos situados por el ajuste de las pausas a la puntuación y los de la primera línea a mano, a partir de una medición de sus siete tramos de voz), `cutscene/prologue.json` y el texto de los fragmentos en `en_us.json` (el español, a mano) | su voz o sus palabras; véase [Sistema de cinemáticas](cinematic-system.md) |
| `tools/sounds/chapter2/past_voices.py` | Las cuatro líneas nuevas del científico del Pasado (`past_01..04`, voz "Past Lab" de ElevenLabs, de los MP3 del usuario, una sola ganancia para el grupo) como Ogg en `tools/sounds/chapter2/voice/`, `cutscene/past.json` (reutiliza el alineado de cues del prólogo) y el texto de los cues en `en_us.json` (el español es a mano) | su voz o sus palabras; ver `docs/temporal/ch2_l3_f12_voice_script.md` |
| `tools/sounds/common/voices.py` | `cutscene/director.json` y los subtítulos del director en `en_us.json`, a partir de sus archivos de voz (`tools/sounds/voice/`) | una de sus voces o sus palabras; véase [Sistema de cinemáticas](cinematic-system.md) |
| `tools/sounds/chapter2/ch2_l1_voices.py` | Las 32 líneas de voz del Nivel 1 del Chapter 2 como Ogg en `tools/sounds/chapter2/voice/ch2l1/` (de los MP3 del usuario en `~/Documents/Union` y `~/Documents/Rowan`, una ganancia para cada uno de los dos grupos; los seis `rowan_loyal_*` pasan por un filtro de megafonía, `pa_filter`), y `cutscene/ch2_l1_voices.json` (clave del texto, hablante, duración, fragmentos como rangos de frases del texto del autor, que lee de `en_us.json`) | una voz o las palabras de una línea; véase [Chapter 2, Nivel 1](../chapter2/level-1.md) |

## Mapa

`tools/map/common/map_generator.py` construye los niveles: los dos del aparcamiento y el nivel 3,
las oficinas.

- **Los parámetros** están al principio del archivo: los del Nivel 1 (`HALLS`, `SIDE_ROOMS`,
  `LOOT`, `SEED`, `WEAR`, luces, props, rarezas...) y `LEVEL_2`, un diccionario de valores
  que cambian para el Nivel 2 (más oscuro, más gastado, `PALE_MEN` por planta,
  `KEYCARD_HALL`, `END = "none"`). `LEVEL_3` es el nivel 3: cada caja de su plano
  (habitaciones, puertas, pasillos, la biblioteca, el búnker), alturas, materiales y sus
  bloques sustitutos, los puntos de spawn de los ganchos. `MENU_SCENE` y `MENU_CAMERA` son
  la escena del menú principal: una planta y la cámara.
- **Módulos** en `tools/map/chapter1/garage/`:

| Módulo | Función |
|---|---|
| `level.py` | Un nivel entero: plantas unidas por pasillos y rampas, el vestíbulo del ascensor o el pasillo de entrada, cuartos laterales, la rampa de salida o la salida con tarjeta |
| `build.py` | Una planta de aparcamiento: estructura, desgaste, props, tuberías y vigas del techo, rarezas, luces |
| `props.py` | Plantillas de props y reglas de colocación; el pasillo queda libre a la altura del cuerpo |
| `mod_blocks.py` | Los estados exactos de los bloques del mod (orientaciones, conexiones, dibujos de manchas), porque `/setblock` toma el estado tal cual |
| `textures.py` | Texturas procedurales de 16×16 y el resource pack del mundo |
| `pbr.py` | Mapas LabPBR 1.3 para cada textura |
| `glyphs.py` | Textos de carteles asignados a pares (orientación, ranura) de `SignTileBlock` |
| `preview.py` | Plano visto desde arriba del nivel y hojas de texturas |
| `menu_scene.py` | La escena del menú principal: una planta, escrita en el mod con los modelos de sus bloques re-texturizados |

- **El nivel 3** tiene sus propios módulos en `tools/map/chapter1/offices/` (solo en el pack del mod):

| Módulo | Función |
|---|---|
| `level.py` | El nivel a partir de `LEVEL_3`: los espacios como cajas de aire, la carcasa a su alrededor (suelo, paredes y techo con los materiales de cada espacio), los accesorios, las zonas y los puntos de spawn; `Placement` gira y mueve el plano hasta la puerta del nivel 2 |
| `checks.py` | Un recorrido por cada sitio donde se puede estar de pie desde la antesala (todas las habitaciones, la biblioteca, la trampilla, el búnker, la puerta a B4; sin dejar ninguno) y una comprobación de que las habitaciones están cerradas salvo por sus puertas. Si falla, el generador se para |
| `textures.py` | Las texturas propias del nivel 3 (moqueta, yeso, placas de techo, vinilo, madera, hormigón), añadidas al resource pack del mundo |
| `furnish.py` | Los muebles: una plantilla por tipo de sala (`FURNISH` en `LEVEL_3`), calculada en el marco propio de la sala desde su puerta principal y lejos de las puertas; las filas, el claro y la mesa del bibliotecario alrededor de la trampilla (`LIBRARY_LAYOUT`); las plantas y relojes del anillo; los estados de las uniones |
| `preview.py` | Plano visto desde arriba del nivel 3 leído de sus bloques, con los muebles y el búnker al lado |

- **El nivel 4** tiene sus propios módulos en `tools/map/chapter1/lounge/` (solo en el pack del mod):

| Módulo | Función |
|---|---|
| `level.py` | El nivel a partir de `LEVEL_4`: sus espacios, la carcasa a su alrededor, lámparas, puertas y escalones, en dos conjuntos de bloques (el pasillo, construido con el nivel 3; el resto, en plena partida) |
| `furnish.py` | Los muebles, las nueve notas y el botín, sala por sala, con huecos libres para lo que traen los puzles |
| `checks.py` | Un recorrido desde Reception que llega a cada celda, una pared entre todas las salas, tres escalones hasta la Calm room; detienen el generador |
| `textures.py` | Las texturas propias del nivel 4 (moqueta burdeos, nogal con banda de latón, paredes y techo crema), añadidas al pack del mundo |
| `preview.py` | Plano visto desde arriba del nivel 4 con medidas y aberturas. `python3 -m lounge.preview` desde `tools/map/chapter1` lo dibuja solo, sin instalar nada |

- **El nivel 5** tiene sus propios módulos en `tools/map/chapter1/lab/` (solo en el pack del mod), a partir de `LEVEL_5`:
  los planos del usuario a 2/3, pasillos de 4 de ancho (los túneles del drenaje, de 5). Las tres capas comparten
  las coordenadas del plano; la capa 2 está `LAYER_DROP` (10) bajo la capa 1, la capa 3 `DRAIN_DROP` (7) bajo la
  capa 2, al este de ella salvo el pie de la escalera de mano; un espacio puede estar `rise` por encima de su capa
  (la antesala del director, su despacho y el pasillo que sale de él, 10 bloques más arriba por la escalera de caracol, `SPIRAL`). Las
  superficies toman el aspecto del espacio al que dan (`STYLE_OF`, `STYLES`: el azulejo del laboratorio, el hormigón
  manchado del drenaje, acero, el del despacho, el nogal del director, los bloques propios del garaje para el pasillo, negro en el pozo).
  El plano se gira en el mundo para que su entrada salga del tramo oscuro del nivel 4 (ahora más largo, 44 bloques)
  por un marco de acero junto a su fondo, al oeste de todos los demás niveles.

| Módulo | Función |
|---|---|
| `level.py` | El nivel a partir de `LEVEL_5`: espacios, aberturas, el tramo de escaleras y la escalera de caracol hasta la antesala, la cáscara alrededor del aire con el aspecto de cada espacio (azulejo blanco, una franja verde al pie, vinilo, paneles de techo; acero y chapa estriada en la esclusa y el marco; los bloques de la biblioteca del nivel 3 en el pasillo de entrada, con sus estanterías a lo largo de las dos paredes; el hormigón del drenaje; el del despacho; el del garaje), luces (fluorescentes; las lámparas enjauladas del drenaje, algunas parpadeando y otras fundidas; los paneles del despacho), puertas de acero, las puertas de la esclusa, la rejilla, las puertas del despacho y la puerta EXIT del nivel 1 con su cartel; la escalera de mano del drenaje y su pozo hasta la trampilla, sus canales y piscinas de agua (colocados al final), pasarelas y barandillas, el derrumbe, las tuberías de sus túneles, su suciedad, el pozo bajo el final del pasillo; dos juegos de bloques (la entrada, construida con el nivel 4; el resto, construido en juego, con su aire); las zonas del archivo del nivel (con la zona del juego del pasillo de entrada y los extremos de su línea, de `CLOUD_GAME`) |
| `furnish.py` | Los muebles de las tres capas sala a sala, la caja de fusibles, lo que hay por ahí (la llave, el detector, los fusibles, los reactivos, el loot), las fichas, los ordenadores, la mezcladora de la sala de químicos, su tubería, las luces de alarma y la trampilla del drenaje; la compuerta del drenaje, las bombas y sus tuberías, las cosas del Hideout y la nota del guardia, el despacho del director; los puntos de aparición de los enemigos, los sujetos, la figura, los enemigos de la alarma, el guardia muerto y los puntos de reinicio |
| `checks.py` | Un recorrido por las tres capas desde el pasillo de entrada que llega a todas las celdas (rodeando los muebles y el derrumbe, fuera del agua de las piscinas; bajando la escalera de mano desde la trampilla), ningún mueble en la boca de una puerta o de un pasillo, pared entre salas, los techos de cada capa bajo los suelos de la de encima, el marco que se abre desde el tramo del nivel 4, cada celda en una zona; detienen el generador |
| `textures.py` | Las texturas propias del nivel 5 (`b5_*`: las del laboratorio, las del drenaje, las del despacho, la escalera de acero y las losas del escombro), añadidas al pack del mundo |
| `preview.py` | Las tres capas una encima de otra con medidas, zonas, aberturas, el agua, las pasarelas, el derrumbe y el pozo de la capa 3. `python3 -m lab.preview` desde `tools/map/chapter1` lo dibuja solo, sin instalar nada |

- **Salida** (`tools/map/common/output/`): el datapack del mod `every_tunnel_level1_mod` (archivos
  JSON de los niveles y `garage:build`), el datapack vanilla `every_tunnel_level1_vanilla`,
  `level_resources.zip`, `level_preview.png`, `level3_preview.png`, `texture_sheet.png`,
  `level3_furniture.png` (el mismo, más grande), `level3_texture_sheet.png`, `level4_preview.png`,
  `level4_texture_sheet.png`, `level5_preview.png`, `level5_texture_sheet.png`, `pbr_sheet.png`. La ejecución muestra los chunks y comandos de
  las dos etapas del build. En el mod
  (en git): la escena del menú, `assets/every_tunnel/menu/scene.json` y los modelos y
  texturas de `block/menu/`.
- **Instalación:** en cada mundo de `INSTALL` que exista: `run/saves/noname_complex` y, si
  está, su plantilla de desarrollo `run/dev_templates/noname_complex`.

El mod ejecuta `garage:build` cada vez que se abre el mundo, así que tras ejecutar el
generador basta con abrir el mundo. `/function garage:build` reconstruye a mano. Ver
[Niveles](../chapter1/levels.md).

## Idiomas

Los archivos de idioma del juego (`assets/every_tunnel/lang/*.json`) se generan, una parte por capítulo: las fuentes son
`tools/lang/src/<parte>/<idioma>.json` (`common`: lo que comparten todos los capítulos; `chapter1`, `chapter2`...). `tools/lang/common/build.py` las une
(`common` primero, luego los capítulos en orden; una clave en dos partes lo detiene) y después `tools/lang/common/spanish_variants.py`
copia `es_es` a `es_ar`, `es_cl`, `es_ec`, `es_mx`, `es_uy` y `es_ve`, porque Minecraft no pasa de un idioma en español a otro.
Los textos escritos a mano van en el archivo de una parte, y luego `build.py`; las herramientas que escriben nombres y
subtítulos (`langfiles.update`) escriben en la parte de su capítulo y reconstruyen. `LangFilesTest` falla si los archivos del
juego no son la unión. `langfiles.write_notes` (que ejecuta `build.py`) escribe también las notas del juego que salen de las fuentes de idioma
(`NOTES`: las tres del Nivel 2 del Capítulo 2) como `assets/every_tunnel/notes/<en|es>/<id>.txt`, así su texto vive una sola vez.

## Bloques

`tools/blocks/common/generate.py` hace los recursos de los 146 bloques del mod. Los bloques en sí
(propiedades, formas, sonidos) se registran en Kotlin (`platform/ModBlocks.kt`, y los del Chapter 2 en `chapter2/platform/Ch2Blocks.kt`); la
herramienta **se detiene si las dos listas de ids no coinciden**. Las rotaciones de los
modelos deben coincidir con las formas de `platform/BlockShapes.kt`. Las texturas reutilizan
los pintores del mapa (`garage/textures.py`), así que los props se parecen al nivel que los
rodea. También escribe los nombres de los bloques en la parte de idioma del capítulo que registra cada bloque
(`tools/lang/src/<parte>/en_us.json`; las demás claves se conservan). Vista previa: `tools/blocks/common/output/blocks_sheet.png`.

## Arte de entidades

- `tools/entity/common/pale_man.py`: unos 2,75 bloques de alto, extremidades largas y finas, manos
  grandes, cuello largo, ojos lechosos, orejas grandes, una camisa de vigilante rota.
  Basado en `tools/entity/chapter1/reference/pale_man_concept.png` (concept art hecho con IA,
  **solo como referencia**, no va en el juego). También escribe plantillas para repintar a
  mano. Sus números `STOOP_*` son su postura encorvada bajo techos bajos (dibujada en la
  vista previa, unos 1,9 bloques de alto); el juego los aplica en
  `chapter1.level2.client.PaleManModel`, que tiene los mismos números.
- `tools/entity/common/guard.py`: una skin estándar de 64×64 con brazos anchos. Chaqueta negra con
  SECURITY en amarillo, placa, radio, botas.
- `tools/entity/chapter1/dead_guard.py`: el vigilante nocturno nº 13 en el Hideout del nivel 5. Un cuerpo de
  jugador (las cajas de la skin) sentado en el suelo contra una pared, las piernas estiradas, las manos en
  el suelo, la cabeza sobre el pecho; el uniforme de `guard.png`, gastado: piel gris, ojos cerrados, barba de
  unos días, mugre y marcas de agua, una rodilla rota.

## GUI

Scripts pequeños, una textura cada uno. Las máscaras se dibujan como texto en el script
(`#` contorno, `o` relleno...), así que son fáciles de editar.

## Sonidos

```
catalog.py (síntesis, una función por sonido) ─┐
cc0_cuts.py (cortes de cc0/ y licensed/)  ─────┼─> generate.py  -> WAV de prueba + index.html
                                               └─> export.py    -> .ogg + sounds.json en el mod
dsp.py: utilidades DSP · audio_io.py: leer/escribir audio
```

- `catalog.py`: cada generador recibe `(rng, variant)` y devuelve un array mono o estéreo. Los sonidos del Chapter 2 (su
  prólogo y su Nivel 1) están en su propio archivo, `catalog_ch2.py`, escrito con las herramientas de `catalog.py`; `catalog.py`
  los añade a su única lista, así que las demás herramientas ven un solo catálogo (un capítulo posterior tendrá un archivo así).
  Los sonidos del Nivel 2 del Chapter 2 se modelan físicamente con `physical.py` (modos de cuerpos golpeados, granos de fricción y
  desmoronamiento, burbujas, una respuesta corta de la sala) para que suenen menos sintéticos; la caída de la tubería es una
  grabación CC0 (`cc0_cuts.py`).
  Los ids siguen los eventos de sonido (`every_tunnel:<id>`). Mono para los sonidos con
  posición en el mundo, estéreo para la música y los sonidos en la cabeza. Sus funciones
  más nuevas (la segunda pasada del nivel 5 y los sonidos que comparte) suenan menos
  sintéticas que los parciales sueltos: `modal_hit` (los muchos modos desiguales de un cuerpo
  golpeado: `bar`, `plate_modes`, `glass_modes`), `thud`, `scrape`, `hinge`, `motor` (un eje y unos
  engranajes girando, no un tono), `air` (gas con una presión que cae), `rail`. Úsalas para
  sonidos mecánicos nuevos. (`ring` es otra función, más antigua.)
- `menu_piano.py`: el tema del menú, una pieza de piano del usuario, llamada desde
  `catalog.py`. Tiene sus propias funciones y semilla para coincidir con el original.
- `menu_theme_ch2.py`: el tema del menú del Chapter 2 (un vals para un piano viejo y un violín solo
  que se va en la parte central, en un disco gastado), con las notas escritas en código, llamado desde `catalog.py`. Toma
  prestadas las funciones de `menu_piano.py` y añade el acabado de grabación antigua (wow y
  flutter, límite de banda, siseo, crujido).
- `sampler.py`: toca una partitura con muestras CC0. Un `Part` es un instrumento de un SoundFont
  tocado por FluidSynth (sus notas, controladores y pitch bends en segundos; `render()` escribe
  un MIDI de un tick por milisegundo y ejecuta `fluidsynth` en seco, sin su reverb ni chorus).
  Un `SamplePlayer` hace lo mismo con una carpeta de grabaciones WAV sin SoundFont (el violín
  solo). Ambos devuelven audio estéreo para que la pieza lo mezcle.
- `soundfonts/`: `fetch.py` descarga los instrumentos CC0 con su SHA-256 (el SoundFont
  Old Piano FB de FreePats y los WAV del violín solo de VSCO 2 CE, en `solo_violin.sha256`); `SOURCES.md` los
  lista. Los `.sf2`, `solo_violin/` y `files/` están fuera de git.
- `dsp.py`: 44,1 kHz, ruido con semilla (con `peaks` resonantes si se quiere), envolventes,
  filtros, `struck()` (modos que suenan desde el reposo, movidos por un impulso de fuerza cuya
  duración apaga los agudos, en parejas que baten). Los bucles se construyen "en
  círculo" (ciclos completos, ruido moldeado por FFT) para que se repitan sin costura;
  `loop_seam()` lo comprueba.
- `cc0_cuts.py`: un `Cut` convierte una grabación en un evento de sonido: fragmentos,
  remuestreo, mono, fundidos, normalización.
- `export.py`: el codificador Ogg pone un número de stream aleatorio en cada archivo, así
  que `export_manifest.json` guarda un hash del audio de cada archivo y los que no cambian
  no se reescriben. Los diffs de git quedan limpios.

Licencias: en `cc0/` solo van grabaciones CC0 (con su fuente en `cc0/SOURCES.md`). Lo que
necesite crédito va en `licensed/`, con su crédito en `CREDITS.md`.
