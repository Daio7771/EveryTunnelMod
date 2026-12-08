# Cómo contribuir

*[English version](../en/contributing.md) · [Todas las páginas](README.md)*

Cómo se trabaja en Every Tunnel. Estas reglas valen igual para personas que para
asistentes de IA; la [última sección](#notas-para-asistentes-de-ia) añade lo que un
asistente necesita saber.

## Idioma

- **Código, comentarios, mensajes de commit, textos del juego: inglés.**
- **Documentación:** inglés y español, las mismas páginas en `docs/en/` y `docs/es/`.
  Cambia las dos en el mismo commit.
- El juego está en inglés (`en_us.json`, la referencia) y en español de España (`es_es.json`,
  copiado también a los demás `es_*`). Los dos se generan: los textos se escriben en las fuentes por capítulo,
  `tools/lang/src/<parte>/<idioma>.json` (`common` para lo compartido, `chapter1`, `chapter2`...), y luego
  `python3 tools/lang/common/build.py`. Los mensajes pintados en las paredes (`wall.every_tunnel.*`) se quedan en inglés a
  propósito. La guía del juego y las notas están en los dos.
- **Los capítulos van aparte.** El código está en tres partes bajo `daio7771.everytunnel`: `common` (el motor y lo que comparten
  todos los capítulos), `chapter1` (los niveles del juego base: `level2` a `level5`, cada uno con `core/`, `platform/` y `client/`; el
  Nivel 1 no tiene código propio) y `chapter2` (la misma forma). Un capítulo tiene sus propios entrypoints, registros, progreso, parte
  de idioma y catálogo de sonidos. `common` nunca nombra a un capítulo (`ChapterBoundaryTest`), y un capítulo usa los puntos de
  extensión de `common` (véase [Arquitectura](common/architecture.md#capítulos)). **Dónde va un fichero nuevo:** lo usa un capítulo
  posterior o el motor (menú, HUD, cinemáticas, progreso, configuración, sistemas, mixins, bloques y registros compartidos) -> `common`;
  lo usan varios niveles del Capítulo 1 -> `chapter1/{core,platform,client}`; un solo nivel -> `chapter1/levelN/...`; un capítulo o nivel
  nuevo -> su propia carpeta. En la duda, `common`, y un motivo en `ChapterBoundaryTest.sharedByName` si su nombre dice Capítulo 1.

## Páginas públicas

`README.md` (GitHub), `INSTALL.md` y `CURSEFORGE.md` (la descripción de CurseForge) son lo que
ven los jugadores. Están solo en inglés, con tono directo, y sin nada técnico: eso va en
`docs/`. La descripción de CurseForge repite lo que un jugador necesita y enlaza a GitHub con
URLs completas (allí no funcionan los enlaces relativos). Cuando cambie algo que ve el jugador
(requisitos, características, mods recomendados, controles), actualiza las tres. No llevan
notas para quien mantiene el mod (cómo publicar, listas de comprobación): eso va en `docs/`,
como [Publicar en CurseForge](common/building-and-release.md#publicar-en-curseforge).

## Código

- **Kotlin** para todo; Java solo para las mixins.
- **La lógica en Kotlin puro, el pegamento en `platform`.** Todo lo que se pueda expresar
  sin tipos de Minecraft (reglas, decisiones, parseo, matemáticas) va en `config`, `core`,
  `systems` o `entities`, con tests unitarios. `platform` y el cliente lo alimentan y
  aplican su resultado.
- **Robusto y claro antes que corto.** Los archivos largos están bien. Mejor nombres
  explícitos y un flujo legible que líneas ingeniosas.
- **Cada archivo empieza con un KDoc** que dice qué hace, cómo encaja y de dónde vienen sus
  datos. Las constantes públicas y las decisiones no evidentes llevan un comentario que
  dice *por qué*.
- **Nunca colgarse por la entrada.** Los archivos de configuración y de nivel informan de
  los problemas con su ruta JSON y usan los valores por defecto (`util.JsonFields`).
- **Vanilla sigue siendo vanilla.** Condiciona cada función a `WorldRules.active` /
  `WorldRules.appliesTo(...)`.
- **Mixins solo donde Fabric API no tiene evento.** Cada una documenta su objetivo y su
  motivo.
- **Hilo del servidor** para el estado del juego; pasa los paquetes al hilo del cliente con
  `client.execute`.
- **El contenido generado sigue siendo generado.** Cambia la herramienta Python y vuelve a
  ejecutarla; nunca edites a mano los JSON, PNG u OGG generados.

## Criaturas

Toda criatura del mod (toda entidad) sigue uno de tres ciclos de vida. Elige el que encaje antes
de escribir sus hooks, y di cuál en el KDoc de su archivo.

| Ciclo de vida | Criaturas | Cómo se pone y se quita |
|---|---|---|
| **Con puesto**: se guarda con el mundo, una por punto de spawn | Pale man, Observer | La genera su hook (`PaleManSpawner`, `ObserverHooks`) la primera vez que un jugador entra en su nivel. Los puntos de spawn ya ocupados se anotan en `data/every_tunnel_<nombre>.dat` (claves "nivel/punto"); `homeKey` y `newGamesSeen` van en su NBT |
| **Mantenida**: nunca se guarda, se rehace cada vez que se construye su nivel | Hunter, Distortion Cloud y Junior, Subject, guardia muerto, director, figura del laboratorio, las personas de la fábrica (Nivel 1 del Chapter 2) | Su tipo desactiva el guardado. Solo se pone con `KeptEntities.spawn`, que la devuelve si su chunk se descarga, y se quita con `KeptEntities.forget` más `discard()` cuando el nivel se vuelve a poner |
| **Pasajera**: vive un momento | Dart, asiento de taquilla, FilmWalker, el científico del prólogo | La genera y la descarta lo que la necesita. No se anota nada |

- **Nunca limpies una criatura con `/kill`.** Sobre algo vivo, `/kill` es daño, no borrado: la
  criatura reproduce su muerte durante 20 ticks y solo entonces sale del mundo. Durante ese
  segundo sigue ahí y su punto de spawn sigue pareciendo ocupado, así que un hook que se ejecute
  justo después del `kill` no genera nada, y cuando ella desaparece nadie la vuelve a generar.
  Así se quedó el Nivel 3 sin su Observer tras CONTINUAR. Descarta desde Kotlin:
  `entity.discard()` la quita al instante. (Las líneas `kill` del generador del mapa son para
  mundos sin el mod; el mod descarta por su cuenta, véase `ObserverHooks.levelsRebuilt`.)
- **Reconstruir el mapa es un reinicio.** En `NewGame.levelsRebuilt` cada tipo de criatura se
  deshace de lo que dejó la construcción y repone lo que su nivel necesita; `NewGame.resetWorld`
  hace lo mismo en una partida nueva y al CONTINUAR. Un tipo nuevo de criatura tiene que
  engancharse a ambos donde corresponda, o conservará restos o no tendrá ninguna.
- **Un punto de spawn se olvida una sola vez, y solo por su dueña.** Una criatura con puesto que
  se quita libera su punto, pero una segunda baja (la que aún moría, después de generar a su
  sustituta) o un sobrante que carga tarde desde su chunk no deben liberar el punto de la que la
  sustituyó. `core.spawn.PostLedger` guarda quién es dueña de cada punto (`ObserverHooks.claim`
  y `forget`). `PaleManSpawner` aún no lo usa: vuelve a generar en el siguiente cambio de nivel.
- **El estado de una criatura vive en la criatura.** Lo que está haciendo (patrulla, persecución,
  banderas) se guarda en su propio NBT (`writeCustomDataToNbt`). Los `.dat` del mundo solo anotan
  lo que ninguna entidad puede: qué puestos están ocupados, la cuenta de partidas nuevas. No
  guardes uno dentro del otro.
- **Mira el log.** Una criatura con puesto escribe cuando se genera ("Observer spawned at ...");
  tras un CONTINUAR, si no sale esa línea, falta.

## Recursos y licencias

- Todo lo propio (código, herramientas, recursos, historia, documentación): todos los
  derechos reservados (`LICENSE.txt`), con vídeos, directos y modpacks permitidos. Hasta la
  0.2.0 era MIT.
- Solo se mete una librería en el jar si su licencia permite compartirla (la de
  LambDynamicLights no); cada una que vaya dentro se lista en `CREDITS.md`.
- Grabaciones: **solo CC0**, con su fuente en `tools/sounds/common/cc0/SOURCES.md`. Los SoundFonts y
  juegos de muestras de la música muestreada igual: CC0, listados en `tools/sounds/common/soundfonts/SOURCES.md`, descargados
  por `fetch.py` y nunca en git.
- Lo que necesite crédito (hoy solo la canción del ascensor) va en
  `tools/sounds/common/licensed/`, `CREDITS.md`, `fabric.mod.json` y los créditos finales.
- **Nada de audio ni recursos generados con IA en el juego** (nada de un servicio generador; la
  música y los sonidos escritos y sintetizados en código por las herramientas están bien). El concept art hecho con IA
  solo se puede usar como referencia (`tools/entity/chapter1/reference/`), nunca se distribuye. La
  única excepción son las **voces con IA**: voces de la biblioteca de ElevenLabs (no
  clonadas), generadas por el usuario y entregadas como archivos (la del director en el nivel 5,
  la del científico en el prólogo del Chapter 2, las del compañero y Rowan en su Nivel 1; ver [Audio](common/audio.md)). La música y todos los
  demás sonidos siguen fuera de los servicios de IA.

## Pruebas

- `./gradlew build` debe pasar (ejecuta los tests unitarios).
- Los cambios que tocan Minecraft se comprueban **en el juego**. Escribe pasos de prueba
  claros: qué hacer y qué debería pasar.
- Para ajustar, usa el [registro `[playtest]`](common/debugging.md#el-registro-de-playtest).

## Commits

- Un commit por paso terminado, en inglés, con el prefijo de la fase:
  `Phase 7: main menu theme`.
- Commit y push solo cuando se pida.

## Páginas de la guía del jugador

Las páginas de `docs/<idioma>/guide/` las dibuja el juego (menú principal, GUIDE; la
compilación las copia al jar y las dibuja `client.screen.GuideScreen`), así que
usan un subconjunto pequeño de Markdown que se lee bien tanto en GitHub como en el juego:

- `# Título`: uno por página, la primera línea.
- `## Sección` y `### Subsección`.
- Párrafos, separados por una línea en blanco. Las líneas de un párrafo se unen.
- Listas con `- ` (un nivel), listas numeradas con `1. `.
- `**negrita**` y `*cursiva*`.
- `---` para una línea separadora.

Nada más: sin enlaces, tablas, imágenes, código ni HTML (`GuideMarkdownTest` hace fallar la
compilación si una página los usa, o si los dos idiomas no tienen los mismos archivos). Nombra las teclas con su valor por
defecto y el ajuste ("la tecla Linterna, F por defecto"), porque los jugadores pueden
cambiarlas.

Reglas para el contenido:

- Escrito para jugadores: corto, cercano, un poco de humor seco está bien.
- **Nada de lore.** La guía explica cómo jugar, no la historia.
- Pistas, no números, salvo en la página *Datos técnicos*.
- Nunca destripar lo que hace el Pale man más allá de lo que un jugador necesita para
  sobrevivir.

## Notas para asistentes de IA

- **Empieza aquí:** lee [Arquitectura](common/architecture.md) y la cabecera KDoc de cada archivo
  que toques. Las cabeceras se mantienen exactas; fíate más de ellas que de la memoria.
- **Pregunta antes de decidir.** Antes de cada paso, hazle al usuario una ronda agrupada de
  preguntas de diseño. Nunca decidas solo lo que el brief no fija (diseño, textos, ajustes,
  alcance). Al usuario le gustan las rondas completas.
- **Responde al usuario en español**; el código y los textos del juego siguen en inglés.
- **Nunca abras el cliente de Minecraft.** Compila y ejecuta los tests, y luego dale al
  usuario pasos de prueba; el usuario prueba en el juego.
- **Commit y push solo cuando el usuario lo diga.** El remoto es SSH, así que el push
  funciona desde una sesión.
- **Envía los artefactos** (borradores de audio, builds, vistas previas) al usuario para que
  los revise.
- **Uso razonable de tokens:** sin exploración innecesaria, sin subagentes salvo que se
  pidan.
- `PROJECT_STATE.md`, en la raíz del repositorio privado EveryTunnel-Stuff (no en este), es el relevo entre
  sesiones: progreso, preguntas abiertas, decisiones. Actualízalo cuando se pida.
- Cuando un cambio deje mal una página de la documentación, arréglala (en los dos idiomas)
  en el mismo paso.
