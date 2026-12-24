# Capítulo 2, Nivel 3

*[English version](../../en/chapter2/level-3.md) · [Todas las páginas](../README.md)*

El Nivel 3 del Capítulo 2 son Los Archivos (The Archives): las oficinas en las que cae el científico tras la caída del ascensor. Una recepción, un pasillo de oficinas, un teatro, una sala
de seis pilares y una Puerta Grande, un laberinto vigilado por los Archivistas, un conducto de ventilación cuya puerta EXIT nunca se abre, un vacío blanco detrás, siete garajes que dejan de ser
lo que eran (el Tesseract) y un pasillo que hay que correr con un muro de vacío detrás, que acaba en un ascensor; el ascensor entrega al jugador al pasado del científico y a la biblioteca de la cuarta dimensión, que acaba en la puerta «Final Level». Se construyó por fases (de la F1 a la F12) en la rama `chapter-2/level-3`
(sale de `chapter-2/prologue`), y el pull request de vuelta a `chapter-2/prologue` se saca de borrador al cerrar el nivel. **En qué punto está: cerrado, F12 hecha** (F9 texturas, luz, sonidos y la ventana; F10 los bloques propios del nivel; F11 la entrega del ascensor; F12 el Pasado y la biblioteca, abajo), listo para la prueba del usuario en el juego: nada de la F12 se ha visto aún en el cliente.

Su código está en `daio7771.everytunnel.chapter2.level3` (`core`, Kotlin puro, y `platform`; las clases del cliente están en `src/client`), aparte del juego base, que nunca lo nombra (véase
[Arquitectura](../common/architecture.md#capítulos)). Sus lugares con nombre usan el formato de anchors del Nivel 1 (`level1.core.Ch2L1AnchorsParser`); su mapa lo construye `platform.Ch2L3Build`
(un `MapBuild`) a partir de `data/every_tunnel/ch2/l3/map.json`, que escribe el generador del mapa.

## Cómo se llega

**Por el ascensor del Nivel 2, sin corte.** Al final del Nivel 2 cae el ascensor de servicio (`level2.platform.Ch2L2Ending`); el nivel se construye si no lo está y el jugador despierta en el suelo
de la recepción (`platform.Ch2L3Wake`: sale del negro de la caída y se incorpora hasta la altura de los ojos; se puede saltar). El primer checkpoint se toma cuando ya está despierto, no antes: salir del mundo
durante la caída o el despertar hace que CONTINUE lo deje de nuevo en el ascensor y repita la caída desde el principio.

Al llegar (`platform.Ch2L3.enter`) se vacían los bolsillos (nada pasa del Nivel 2), la resistencia, la sed y la batería quedan como dice `level.json` (`start`: todo lleno), las lámparas también (`lights`)
y el jugador está en el anchor del despertar. **Jugándolo** (`Ch2L3.active`), `Chapter2` le da la supervivencia del juego base a través de `PlayerRules`: puede recibir daño, la sed y la batería bajan, se dibujan las
barras y los pasos hacen ruido (`rules`).

## El estado, los contadores y la partida guardada

`core.Ch2L3State` solo tiene dos estados, `START` y `AWAKE`: el nivel no es una línea de encuentros con un estado cada uno (al modo del Nivel 2), sino un conjunto de lugares que deciden qué hacer
a partir de **contadores** (`Ch2Progress.ch2L3Counter`) y de la **zona** en la que está el jugador. Los contadores van dentro de la instantánea del checkpoint (`core.Ch2L3Snapshot`), así que una muerte
deshace lo hecho desde entonces, y **el mundo sigue a los contadores**: los objetos, los bolsillos, los pilares colocados, la Puerta Grande, los muros rojos y los cazadores se ponen en su sitio con una
sola sincronización (`Ch2L3Objects.sync`) cada vez que el nivel arranca. Los que se usan:

| Contador | Significado |
|---|---|
| `obj_<oficina>` (1/0) | El objeto de esa oficina se ha recogido (`blueprint`, `hard_hat`, `flask`, `geiger`, `guard_light`, `wire_cube`, y las dos oficinas de Botín `loot_a`, `loot_b`) |
| `loot_thrown` (0..2) | Botín lanzado; el Botín que se debe es el recogido menos este |
| `placed_<id>` (1/0) | Ese objeto está en su pilar |
| `redwall_<n>_closed` (1/0) | El muro rojo `n` se ha cerrado a la espalda del jugador |
| `wrench_taken`, `wrench_kills` | La llave inglesa está recogida; cuántos Archivistas ha matado (se rompe en `objects.wrenchUses`) |
| `killed_<puesto>` (1/0) | El Archivista de ese puesto está muerto y no se vuelve a poner hasta que una muerte deshaga el contador |

**Checkpoints** (`level.json`, `checkpoints`; entrar en la zona, una vez, lo toma si está por delante del último tomado): `reception` (`reception_wake`), `pillars` (`cp2_pillars`), `ventilation`
(`cp3_ventilation`; los muros rojos quedan entonces cerrados para siempre), `white_room` (`cp4_white_room`) y `chase` (`cp5_chase`). Dos pantallas CRT también guardan (más abajo). Una muerte devuelve al
último lugar guardado con el estado, los contadores y los bolsillos de ese momento, con la vida y los recursos llenos, y arranca el nivel de nuevo allí (`Ch2L3.onStart`); CONTINUE
(`Ch2L3.continueFromMenu`) hace lo mismo desde el menú y conserva el camino de vuelta al Capítulo 1 (`Ch2Return`). Salir del mundo conserva la partida guardada.

## El recorrido

| Lugar (zona) | Qué ocurre | Fase |
|---|---|---|
| Recepción (`zone_reception`) | El despertar, checkpoint 1, una CRT que guarda. La puerta reventada del ascensor | F1, F4 |
| Pasillo y oficinas (`zone_corridor`, `zone_<objeto>`) | Seis oficinas, cada una con un objeto en el escritorio, dos con Botín. Aquí nadie caza | F1, F2 |
| Cruce y salas (`zone_junction`, `zone_halls`) | El camino de vuelta al Teatro; el ruido del Botín aún no despierta a nadie | F1 |
| Teatro (`zone_theater`) | Gradas, una cabina de proyección, una CRT que guarda, la llave inglesa | F1, F4, F5.5 |
| Sala de los pilares (`zone_pillars`) | Checkpoint 2, seis pilares, la Puerta Grande | F3 |
| El laberinto tras la Puerta Grande | Seis Archivistas emboscados, diez escondites, dos Nubes de Distorsión, tres muros rojos, nueve CRT de pista | F4 a F6 |
| Ventilación (`zone_ventilation`) | Checkpoint 3; el conducto acaba en la puerta EXIT que nunca se abre | F6, F9a |
| El foso (`zone_exit_pit`) | El suelo cede; la caída al blanco | F9a |
| Sala Blanca (`zone_white_room`) | Checkpoint 4; una ventana a una sala vacía; una puerta | F7, F9B |
| Garajes 1 a 7 (`zone_garage_<n>`, `zone_corridor_<n>`) | El Tesseract: el mismo garaje, distorsionándose | F7.5 |
| Agujero y sala final (`zone_final`) | La caída por el agujero, seis segundos de blanco, una segunda puerta | F7.5 |
| Persecución (`zone_chase`) | Checkpoint 5; 150 bloques que correr con el muro detrás | F8 |
| Sala del ascensor (`zone_end`) | El ascensor: el blanco que entrega al jugador al Pasado | F8d |
| Sala y laboratorio del Pasado (`zone_past`, `zone_past_lab`) | El laboratorio del prólogo visto por un corte en su pared; el científico nota al jugador; la corrupción | F12A |
| Biblioteca (`zone_library`) | Cinco libros, el Stone Maw, el blanco, la puerta «Final Level» | F12B, F12C |

## Los objetos, los pilares y la Puerta Grande

**Siete clases de cosa** (`core.ArchiveObjects`, `platform.Ch2L3Objects`, `ArchivePropBlock`, `ArchiveLootItem`): los seis objetos del puzle (Plano, Casco, Matraz, Contador Geiger, Luz de guardia, Cubo
de alambre; ítems `archive_<id>`, `maxCount` 1) y el Botín, un señuelo de ruido que se lanza y se apila hasta 2. Cada uno está en un pequeño bloque de atrezo sin colisión sobre el escritorio de una oficina; un
clic derecho lo recoge (un sonido, la barra de acción lo nombra). Todos están **bloqueados** al jugador: no se pueden tirar, mover ni perder (una comprobación periódica del servidor borra los que haya en el suelo y
devuelve lo que se debe, como el `Ch2L1KeyItems` del Nivel 1). El Botín se lanza con clic derecho en un arco corto (`ThrownLootEntity`); donde cae hace ruido (`NoiseSystem.emit`, origen `INTERACT`, radio
`objects.lootNoiseRadius`) con su propio sonido, un lanzamiento por segundo.

**Los seis pilares** (`core.ArchivePillars`, `platform.Ch2L3Pillars`; el orden es el de `pillars` en `level.json`): un clic derecho en un pilar con el objeto en la mano lo coloca. Cada pilar tiene un marco con un dibujo en
tiza de su objeto (`ChalkFrameBlock`, sin texto), la única pista. Un pilar equivocado lo rechaza (el objeto se queda) con un golpe y un ruido de radio `objects.wrongPlaceNoiseRadius`. Al colocar el sexto se abre la
**Puerta Grande** en una cinemática saltable de unos diez segundos (`core.BigDoorScene`: planos A, B y C, el mecanismo, la junta, las hojas; el cliente sacude la cámara), y queda abierta (la sostienen los contadores).

## Pantallas CRT

Los 12 bloques `crt_screen` (`core.ArchiveCrts`, `platform.Ch2L3Crts`, `client.Ch2L3CrtScreen`): un clic derecho abre una pista a pantalla completa en texto verde (la traducción `every_tunnel.ch2.l3.crt.<id>`). Las dos que
**guardan** (`crt_reception`, `crt_theater`) hacen del estado, los contadores y los bolsillos del momento la partida guardada allí; una muerte o CONTINUE devuelve al jugador frente a esa pantalla. Las otras diez (nueve en el
laberinto, una a su entrada) solo muestran su pista. Sin límite y sin ruido.

## Los Archivistas, el laberinto y la llave inglesa

**El Archivista** (`platform.ArchiveHunterEntity`, cerebro `core.ArchiveHunterBrain`, modelo GeckoLib y animaciones de `tools/entity/chapter2/archive_hunter.py`) es un operario de mantenimiento olvidado. Seis están
emboscados en los puestos del laberinto (`hunters.posts`, `maze_1..6`, `afterBigDoor`: no están hasta que se abre la Puerta Grande, y se vuelven a poner en cada arranque con ella abierta); están quietos mirando hacia el yaw del
anchor hasta que oyen (`NoiseSystem`, amortiguado `wallMuffle` por bloque sólido) o ven (un cono de `fovDegrees` dentro de `sightRange`, la mitad si el jugador va agachado, con línea despejada). El cerebro: `WANDER`,
`LISTEN`, `INVESTIGATE`, `CHASE`, `SEARCH`, `RETURN` (ver gana a oír). Son lentos y torpes (velocidad de persecución 0,95 de la de un jugador que camina) y el golpe se anuncia: la llave inglesa sube durante
`windupSeconds` y el jugador puede salir de su alcance. Un golpe quita `hitFraction` (la mitad) de la vida máxima, así que dos matan; el primero también lanza hacia atrás al jugador (`knockback`) y el Archivista se
tambalea `recoverSeconds`, quieto, mirándolo. Solo se les puede hacer daño con la llave inglesa (y `/kill` y el vacío).

**Escondites** (`core.ArchiveHiding`, `platform.Ch2L3Hiding`; anchors `hide_1..10`): huecos de un bloque entre dos pilas de cajas de archivo en las paredes del laberinto. Un jugador a menos de `radius` de uno y quieto
`stillSeconds` está escondido: no lo ven ni lo golpean salvo que un Archivista esté a menos de `findDistance`, y lo que se haga dentro de `quietRadius` no hace ruido.

**La llave inglesa** (`core.ArchiveWrench`): está en el Teatro; un golpe mata a un Archivista y tras `objects.wrenchUses` muertes se rompe. Su estado son los contadores de arriba.

**Los muros rojos** (`core.ArchiveRedWalls`, `platform.Ch2L3RedWalls`): tres rejas (`redwall_1..3`, cristal rojo como barrotes) que se cierran a la espalda del jugador cuando está a más de `closeDistance` pasada la
abertura, a no más de `reach` a lo largo del camino y `sideReach` de su eje: el camino de vuelta se cierra y solo se puede seguir. Una muerte antes del checkpoint 3 los abre de nuevo.

**Nubes de Distorsión** (`platform.ArchiveClouds`): dos del juego base, en medio de los dos pasillos rectos más largos (`cloud_maze_1..2`), letales si se las mira; se van cuando nadie ha mirado hacia ellas durante un
rato, así que el jugador se da la vuelta, espera fuera de su vista y pasa.

**El Unknown Guard** (`core.UnknownGuard`, `platform.UnknownGuards`): un easter egg. La primera vez que arranca una partida, un dado (`chance`, 1 de 6) decide si una figura negra de ojos blancos muertos y sonrisa está
lejos, en el laberinto, observando; desaparece sin dejar rastro cuando el jugador se acerca a `vanishDistance` o lo mira fijamente `stareSeconds`. Una vez visto, se olvida.

## El EXIT de la Ventilación y la caída

El laberinto acaba en la Ventilación, un conducto bajo (estilo `vent`) que termina en la `emergency_door` del mod con el cartel `exit_sign` encendido encima, enmarcada con el revestimiento de la cabina. Nunca se abre
(`core.ArchiveExit`, `platform.Ch2L3Exit`; `level.json`, `exit`). A menos de `triggerDistance` de ella, los últimos siete bloques de suelo del conducto (la compuerta del plano `exit_floor`) **se agrietan** durante
`crackSeconds` (polvo, un crujido) y luego caen con un estruendo; al agrietarse, las paredes del conducto se pelan a blanco a parches (`exit_peel_1..6`, primero las más cercanas a la puerta). Quien esté encima cae a un foso
blanco (`exit_pit`, de 14 de profundidad para que el fundido acabe antes del aterrizaje), donde el salto `tp_escape` lo lleva a la Sala Blanca. Cuando nadie está a menos de `holdDistance` durante `resealSeconds`, el
suelo vuelve a estar entero (así se repara también un mundo cerrado a mitad de caída).

## El área blanca, la ventana y el Tesseract

**La cadena de teletransportes** (`core.ArchiveTeleports`, `platform.Ch2L3Teleports`; `level.json`, `whiteArea.hops`): pisar el anchor `from` de un salto funde la pantalla a blanco (`fadeOutSeconds`), pone al jugador en
`to`, puede dejarlo ciego e inmóvil (`holdSeconds`) y funde de vuelta (`fadeInSeconds`); un enfriamiento evita bucles, nada lleva de vuelta y nada en el blanco hace daño. Un salto puede tener un **título** en letras
grandes cuando se va el blanco (el primer garaje: «The Tesseract»). Los saltos: `tp_escape` (del foso a la Sala Blanca), `tp_white_door` (de la puerta al garaje 1), `tp_hole` (del agujero a la sala final, seis segundos
retenido) y `tp_final_door` (a la persecución).

**El vacío blanco** es el bloque `every_tunnel:white_void`: blanco puro emisivo, sin sombreado de caras ni oclusión ambiental, porque ningún bloque vanilla es de verdad blanco (el paquete de recursos del Capítulo 1 recolorea los
sustitutos y el sombreado de caras de vanilla los vuelve grises). Sus dos puertas (`core.ArchiveTeleports`, `platform.Ch2L3WhiteDoors`) son compuertas del plano con el bloque `white_door` del mod, se abren con un clic
(con su propio sonido) y se cierran cuando nadie está a menos de `FAR`.

**La ventana (F9B, recortada en la F13).** La pared oeste de la Sala Blanca tiene una ventana de diez bloques de ancho, de bloques `barrier` invisibles y sólidos (el jugador no puede salir, pero ve a través). Detrás está la **sala del
Horizonte** (`horizon_hall`, x 70..98, z 14..29, ocho de alto, blanca, sin luz, a la que nadie entra), cuya pared del fondo es negra y lisa (`HORIZON_FAR` en `decor.py`, un marcador) sin nada encima. La F9B colgó ahí un agujero
negro (una imagen de 128 teselas, con su propio rumor); la primera prueba lo encontró "slop" y la F13 quitó la imagen, su bloque (`every_tunnel:horizon`), su sonido (`ambient.ch2l3.horizon`) y el código que lo reproducía.

**Los garajes** (el Tesseract; `tools/map/chapter2/ch2l3/garages.py`, que ejecuta siete veces el generador de garajes del Capítulo 1 con el desgaste, las pegatinas y el desorden apagados, como herramienta: ningún código
del Capítulo 1 entra en el mod). Siete salas en serpentina (las impares van hacia el este, las pares hacia el oeste, unidas por pasillos de cuatro de ancho `corridor_k` en las paredes norte y sur), limpia la primera y cada
una más distorsionada, **de forma acumulativa**:

| Garaje | Distorsión |
|---|---|
| 1 | Limpio, luz fija (el primer nivel del Capítulo 1 como era) |
| 2 | Todas las lámparas parpadean (`level.json`, `lights`: `zone_corridor_k`, `zone_garage_k`, desde el garaje 2) |
| 3 | Estanterías sueltas de tres de alto, con libros caídos (Nivel 3 del Capítulo 1) |
| 4 | Dianas de dardos en las paredes, cada una con una bandeja de dardos vacía sobre una mesilla (Nivel 4 del Capítulo 1) |
| 5 | Tres pequeños Hunters negros (Nivel 5 del Capítulo 1) corren hacia el jugador al entrar en la sala y, al alcanzarlo, se detienen y lo ignoran, sin hacer daño (`core.ArchiveGarages`, `platform.Ch2L3Garages`) |
| 6 | El científico está lejos, de espaldas; a menos de `triggerDistance` se apagan todas las lámparas durante `blackoutSeconds` y ya no está cuando vuelven |
| 7 | Una ventana de cristal en la pared sur; detrás, en una celda sellada, el Observant Guard roto (`ObservantGuardEntity.display`, sin IA, inmóvil) mira hacia la sala; en el pasillo, un agujero de 2 x 2 sobre un foso blanco de 14 de profundidad |

Todo lo coloca un generador con semilla, solo donde cada celda es aire libre, así que el mapa es el mismo en cada ejecución. El agujero deja caer al jugador en la sala final (una sala blanca, retenido seis segundos en el
blanco), cuya puerta lleva a la persecución.

## La persecución

Un pasillo de 150 bloques (espacio `chase`, x 100..249, z 2..6) con un **muro de vacío** detrás del jugador (`core.ArchiveChase`, `platform.Ch2L3Chase`; `level.json`, `chase`): un jugador en `zone_chase` lo pone en marcha
`startDelaySeconds` después, a `headStart` bloques de su cara; avanza a `speed` (4,0 bloques por segundo) y sube hasta `topSpeed` (5,0) en `rampSeconds` (20), convirtiendo en vacío cada bloque que pasa (un aspecto
blanqueado y brillante: el pasillo es blanco), y mata (un golpe `fallingBlock`) a quien esté a menos de `killMargin` de su cara. Un sprint son unos 5,6 bloques por segundo y un paseo 4,3, así que dudar y saltar cuestan
ventaja pero una carrera recta es justa. En el pasillo: seis saltos sencillos (`chase_jump_1..6`), pilas y zigzags, y cuatro **caídas** (`falls`: cajas que bajan del techo por algunos carriles, `fallLead` bloques antes del
jugador). Sus chunks se mantienen cargados a la fuerza mientras corre (`setForced`) para que ni el muro ni la reposición se salten un bloque. Una muerte reinicia en el checkpoint 5 y repone el pasillo desde el plano
(`Ch2L3Build.planState`).

Lo que siente el jugador (`client.Ch2L3ChaseFeel`, un paquete `ch2l3_chase` cada dos ticks con la ventaja y si hay un salto cerca): la cámara tiembla (`CameraShake.ambient`) más cuanto más cerca está el muro; un latido
(`event.ch2l3.chase_heartbeat`) que se acelera con la distancia; la respiración (`event.ch2l3.chase_breath`) mientras está sin aliento (menos de la mitad de la resistencia, sin estar agotado); y la tecla de salto como una
tecla que pulsa, desde tres bloques antes de cada salto hasta tres después. Una niebla oscura de humo (partículas vanilla) va delante de la cara del muro, con un retumbar en ella (`event.ch2l3.chase_rumble`, tres variantes
cada dos segundos) y el estruendo de la captura (`event.ch2l3.chase_caught`). `ArchiveChaseTest` simula a un corredor con la regla de la resistencia con los números reales del jar, así que un ajuste que haga la
persecución injusta rompe la build.

## El ascensor y el final

El pasillo acaba en un ascensor (`core.ArchiveLift`, `platform.Ch2L3Lift`): tres compuertas en la última columna se abren desde el centro cuando un jugador está a menos de 6 bloques (`event.ch2l3.lift_door`). Entrar en la
cabina (la sala del final, estilo `lift`, de 5 x 5) lo retiene; la puerta se cierra desde los bordes, la cabina tiembla, el indicador de planta sobre la pared del fondo cuenta hacia atrás por plantas que no existen, el
muro de vacío golpea la puerta (sacudida de cámara, el estruendo de la captura) y la pantalla se funde a blanco, con el zumbido de la cabina (`ambient.ch2l3.cab_hum`). Cuando el blanco es total se lleva al jugador al vestíbulo del Pasado (`past_arrival`) y el blanco se aclara (`ArchiveLift.HAND_OVER_AT`, tick 180: el blanco se sostiene tres segundos más que al principio, F13). Lo que sigue es el Pasado y la biblioteca, abajo; la parte propia del ascensor acaba ahí. Dentro de la cabina hay un casco.

## El Pasado (F12A)

Un vestíbulo blanco que mira al norte (`past_hall`, x 126..153, z 50..63) y, por un corte en su pared norte, el laboratorio del prólogo (`past_lab`), la misma sala que la del prólogo: ambos están en terreno libre entre el laberinto y los garajes, así que los límites del plano no crecieron. El `past()` de `decor.py` pone el plano del prólogo (`prologue_room.json`, la única fuente) en la esquina del laboratorio; el curso de la pared es gris como en el prólogo, el corte (x 136..149) es barrera invisible (el jugador ve pero no cruza) y su borde se deshace en vacío blanco hacia el oeste. `core.ArchivePast` es la escena en Kotlin puro y `platform.Ch2L3Past` la reproduce, desde el tick en que un jugador pisa por primera vez `zone_past` o `zone_past_lab`:

1. El científico (`ScientistEntity`, anchor `past_scientist`) trabaja en su banco y dice las dos frases tranquilas del prólogo (`prologue_01`, `prologue_02`), con el zumbido, el contador Geiger y las lámparas parpadeantes del prólogo (las luces de la propia sala, movidas a donde está el laboratorio).
2. Tras una pausa **nota al jugador**, se vuelve hacia él y pregunta quién es y cómo ha entrado (`past_01`, `past_02`, la misma voz que la del prólogo, ElevenLabs «Preview 3», la única excepción de audio con IA del proyecto).
3. El jugador ha tocado el tiempo e impide su conversión en Pale man, así que **todo se corrompe**: las lámparas parpadean cada vez más, el blanco (`white_void`) se come el laboratorio y luego el vestíbulo bloque a bloque hacia el jugador, la cámara tiembla, la pantalla destella, y él dice `past_03` y `past_04`, perdido. Cada frase suena desde él con subtítulos que dibuja el cliente (`Ch2L3PastSubtitles`).
4. El corte a blanco, mantenido un momento; al acabar se devuelven los bloques que se llevó el blanco. Nada de la escena se guarda: salir de las zonas, morir o salir del juego la termina y la siguiente visita empieza de nuevo; una escena que llegó al final no se repite hasta que el jugador se haya alejado.

## La biblioteca de la cuarta dimensión (F12B)

Cuando el blanco del Pasado se mantiene, el jugador aparece en `library_arrival` (`Ch2L3Library.arrive`), siguen dos segundos de silencio y el blanco se aclara en tres; sin texto. La biblioteca es la copia propia del Capítulo 2 del puzle de libros del Nivel 3 del Capítulo 1 (ningún código del Capítulo 1 entra en el mod), una isla de 40 x 40 al este del plano (x 272..311, z 60..99, seis de alto, estilo `wood`; `zone_library`): estanterías por las paredes y en filas, un claro con el mostrador de la bibliotecaria (una U de mostradores abierta al sur), un fichero de catálogo y un hueco de 5 bloques en la pared norte reservado para la puerta. Sus anchors: `library_arrival`, `library_pale_home`, `library_book_1..5` y `library_return_1..5`.

**Los libros** (`core.ArchiveLibrary`, `platform.Ch2L3Library`, `LibraryBookBlock`): cinco libros yacen en sitios fijos, los mismos cada vez. El jugador lleva uno a la vez en la mano (sigue a la ranura elegida, uno tirado vuelve de inmediato, sin correr, aquí y en el cliente), y un clic derecho en el mostrador lo entrega en el siguiente de cinco sitios libres; morir devuelve el llevado a su sitio y conserva los del mostrador. El contador sobre la barra de objetos dice «n / 5», pero desde el segundo libro el número tras la barra se corrompe (`ArchiveLibrary.DENOMINATORS`: 3.14…, 999, -1, ∞) mientras n sigue siendo honesto. Nada se guarda: salir del mundo reinicia la biblioteca.

**El Stone Maw** (`core.ArchivePaleMan`, `platform.Ch2L3PaleMan`): el científico corrompido como Stone Maw (no el Pale man del Capítulo 1: elegido tras la primera prueba), que es la criatura propia del Nivel 2 (`VibrationCreatureEntity`, mismo cuerpo, mismo cerebro) dirigida por su gancho `driver` con números y oídos propios (un poco más rápido que en el Nivel 2). Caza por sonido como en el Nivel 2 dentro de `zone_library`, un escalón más fuerte mientras el jugador lleva un libro (hasta ir en sigilo se oye, caminar es ruidoso); entregar un libro es un golpe fuerte en el mostrador que lo atrae. Su golpe mata: el jugador vuelve a la puerta. No oye nada en los diez primeros segundos. Usa los sonidos de la criatura del Nivel 2; aún nada nuevo.

## El blanco y la puerta «Final Level» (F12C)

El quinto libro en el mostrador inicia el final (`core.ArchiveLibraryEnd`, `platform.Ch2L3LibraryEnd`): un anillo de blanco se extiende desde el mostrador y cubre cada bloque de la biblioteca (suelo, paredes, techo, estanterías, libros; no los bloques con inventario, las luces invisibles ni los bloques de la sala) en 15 s (`WHITE_TICKS`), algo irregular por un azar con hash, como máximo 500 bloques por tick, con un zumbido sintetizado que sube (`event.ch2l3.library_white`) y se corta en seco en su punto más fuerte. El Stone Maw **se queda quieto** (`Ch2L3PaleMan.freeze`) y el anillo se lo lleva al alcanzarlo. Tres segundos después de que el blanco esté completo el **tapón** de la pared norte de la biblioteca (6 x 4, compuertas del plano `library_gate_plug_*`: pared cerrado, aire abierto) desaparece con un estruendo y deja ver la **sala de la puerta «Final Level»** (F13, `library_gate`: un nicho de piedra con dos faroles en el suelo), y el nombre de la puerta se muestra como título (`title.every_tunnel.ch2.l3.final_level`). La puerta es una puerta sencilla de 3 de ancho y 4 de alto, de bloques de hierro en un marco de ladrillos de piedra (el tamaño de la salida del Tesseract en las oficinas del Nivel 4). Cuando un jugador se acerca a 10 bloques (`DOOR_OPEN_DISTANCE`) se desliza abierta tras medio segundo, columna a columna desde el oeste (`ringsOpen`, compuertas `final_door_<columna>_door`), sobre el blanco que hay detrás. Entrar en el umbral (`entersDoorway`) cubre la pantalla de blanco y, al cabo de un segundo, entrega al jugador al **Nivel 4** (`Ch2L3LibraryEnd.onFinished`, cableado en `Chapter2.intoTheOffices`: `Ch2L4.enter`, el pasillo de oficinas a la salida del Tesseract); si no se puede entrar en el Nivel 4 se muestra en su lugar la tarjeta «To be continued» (`Ch2L3Lift.card`) (la historia: el jugador sale del teseracto sin darse cuenta y llega a 1997). Si la biblioteca empieza de nuevo se devuelve lo que el blanco se llevó desde el plano (`Ch2L3LibraryEnd.reset`, con `Ch2L3Build.planState`) y se cierran tapón y puerta.

## El mapa

El mapa lo escribe el generador `tools/map/chapter2/ch2l3/generate.py [--install]` a partir de `layout.json` (espacios con un `box [x0, z0, x1, z1]`, sin el extremo lejano, una `height`, un `style` y una `zone` opcional;
el laberinto (`maze.py`) a partir de una semilla fija; las oficinas, pilares y CRT; `garages.py`; la decoración en `decor.py`), lo comprueba (`checks.py`) e instala `map.json` y `anchors.json` en
`data/every_tunnel/ch2/l3/`. Coordenadas: x este, z sur, y arriba, el suelo en y 0, el origen del mundo en (1024, 64, 1536). Las comprobaciones incluyen que ningún par de espacios se solape salvo las salas `wood` puestas
a mano, que ningún par de islas (sala blanca, sala final, persecución, sala del ascensor, garajes, celda del guardia) comparta una celda transitable salvo la persecución y la sala del ascensor, que une la puerta del
ascensor, que cada lugar con nombre tenga dónde pisar y que la cadena se pueda recorrer. Nunca se edita la salida a mano. Los estilos son `wood` (el aspecto propio de las oficinas, F10A), `archive` (el laberinto, F10B), `vent`, `white`, `chase` (sin lámparas; sus bloques brillan), `lift` y `garage`. Las texturas del jar salen de `python3 tools/blocks/common/generate.py` (`lift_door`,
`lift_cab`, `white_door`, `chase_wall`, `chase_floor`, los bloques de la F10 de arriba...).

## Los bloques propios del nivel (F10)

Cada superficie del nivel es un bloque del mod, dibujado por `tools/blocks/common/generate.py` (nunca a mano) y registrado en `Ch2Blocks`; el aspecto es el de una oficina
descuidada de los años 70 y 80. El `layout.json` del mapa los nombra en los `blocks` y `layers` de cada estilo, y `Ch2L3PlanBlocksTest` comprueba que el plan usa cada uno.

- **F10A, la cáscara de las oficinas** (estilo `wood`): `office_parquet` y `office_parquet_worn` (suelo), `office_panel` y `office_trim` (el friso y su moldura), `office_wallpaper` y `office_wallpaper_stained` (paredes) y `office_ceiling` (losetas).
- **F10B, el teatro y el laberinto:** el teatro tiene `theater_stage`, `theater_carpet`, `theater_curtain`, `theater_screen` (la pantalla se rellena antes que su marco, porque `put` respeta lo ya colocado), `theater_booth`
  y `theater_seat` (escaleras, `TheaterSeatBlock`). El laberinto tiene su propio estilo `archive`: `archive_linoleum` y `archive_linoleum_worn`, `archive_cabinet` y `archive_cabinet_scuffed` (un friso de archivadores), `archive_trim`,
  `archive_shelf` y `archive_shelf_boxes` (la parte alta de la pared) y `archive_ceiling`. Los escondites se cierran con `archive_boxes` (el `hide_cover` del layout).
- **F10C, mobiliario y accesorios:** `office_shelf` (las estanterías de la recepción y de las oficinas), `office_desk_wood` (el cuerpo de las mesas) y `office_desk_top` (una losa del mod: laminado arriba, madera desnuda en el canto;
  el `desk_top` del layout, colocado como `[type=bottom]`; el bloque de objeto dibuja esas dos texturas en su propia losa, y `Ch2L3Objects.DESK_TOP` y la comprobación de huecos de los pilares usan este bloque), `big_door_leaf` y
  `big_door_frame` (la compuerta de la Puerta Grande y su marco y junta, que sustituyen a las tablas carmesí y al cobre encerado) y `ceiling_pipe` (una losa colocada como `[type=top]` en los pasillos; la lista `SOFT` de `level.py` la conoce,
  así que las comprobaciones siguen tratándola como algo bajo lo que se puede pasar).

Lo que sigue siendo vanilla, a propósito: los faroles (`lamp`), la alfombra roja (`rug`), el roble oscuro descortezado de los pilares, los barrotes de hierro de los muros rojos, el panel de cristal y los escalones de abeto del teatro, el conducto de ventilación y los garajes.

## Los archivos de datos

El jar lleva los valores por defecto en `data/every_tunnel/ch2/l3/`; un archivo del mismo nombre en `config/every_tunnel/ch2/l3/` ocupa su lugar mientras sea utilizable, y `/et reload` los vuelve a leer (junto con los de los
Niveles 1 y 2). `anchors.json` y `map.json` son del generador; `level.json` es a mano. **`level.json`** (`core.Ch2L3Level`, `Ch2L3Data`; cada bloque posterior a `checkpoints` es opcional):

| Clave | Contiene |
|---|---|
| `rules`, `start`, `lights` | `flashlight` y `noise`; los recursos al llegar (todo lleno); las lámparas de cada zona `on`, `flicker` u `off` |
| `objects` | `pickupReach`, `lootNoiseRadius`, `lootCooldownTicks`, `lootThrowSpeed`, `lootGravity`, `wrongPlaceNoiseRadius`, `wrenchUses` |
| `pillars` | Los objetos en el orden de los pilares |
| `hunters` | `posts` (`id`, `anchor`, `afterBigDoor`, `ambush`, `patrol` opcional) y los números del cerebro (vagar, oído, vista, velocidades, golpe, empuje...) |
| `crts` | `id` (el anchor frente a ella) y `saves` |
| `redWalls`, `hiding`, `clouds`, `unknownGuard` | Las reglas del laberinto de arriba |
| `whiteArea` | Los saltos (`from`, `to`, tiempos opcionales, `radius`, `title`) y las dos `doors` |
| `garages` | Los `hunters` del garaje 5, el `scientist` del 6 y el `guard` del 7: `zone`, `anchor` y sus números |
| `exit` | La puerta EXIT: `doorAnchor`, `floorGate`, `pitZone`, las distancias y los segundos |
| `chase` | `zone`, los anchors, las velocidades, `headStart`, `killMargin`, `fallLead`, `falls` |
| `checkpoints` | En orden: `id`, `anchor`, `zone` |

## Comandos de depuración

`level3.platform.Ch2L3Commands`, nivel de operador 2, **solo en ejecuciones de desarrollo** (`/et ch2 l3 ...`):

| Comando | Qué hace |
|---|---|
| `enter` | Empieza el nivel (construido antes si no lo está); sales de los demás niveles de los Capítulos 1 y 2 |
| `state` / `checkpoint` | Tu estado; el último checkpoint tomado |
| `goto <anchor>` | A cualquier anchor (`zone_<lugar>`, `garage_k_in`, `cp5_chase`, `exit_door`...) |
| `objects [reset]`, `give <objeto\|wrench\|all>` | Los contadores de los objetos (y olvidarlos); poner uno en los bolsillos |
| `pillars [reset]`, `pillars place <1..6\|all>`, `door open\|shut` | El estado del puzle; colocar pilares; la Puerta Grande al instante |
| `hunters [put\|clear]`, `guard [put\|clear]` | Los puestos de los Archivistas, el Unknown Guard |
| `redwalls [reset]`, `redwalls close\|open <muro\|all>` | Los muros rojos |
| `crt`, `crt use <id>` | Las pantallas; usar una como si se hubiera hecho clic |
| `chase` | El estado de la persecución en el chat |
| `library [start\|arrive\|fill\|end]`, `library pale [put\|clear]` | La biblioteca: empieza el puzle; llegas como desde el Pasado; pone cuatro libros en el mostrador; inicia el blanco de inmediato; el Stone Maw |

Los jars de prueba (`-PtestBuild`) tienen el **menú de trucos** de la F8 (`core.Ch2HackMenu`): botones que envían estos comandos como si los escribiera el jugador (una columna «Nivel 3: el final» lleva a la persecución, la puerta EXIT y el Pasado, lanza los comandos de la biblioteca y te lleva a la sala de la puerta Final Level).

## Tests

En `chapter2/level3/core` (Kotlin puro, sin Minecraft): `Ch2L3LevelTest` (el `level.json` del jar sin problemas, checkpoints en el orden del recorrido, un override roto vuelve a lo anterior), `ArchiveObjectsTest`,
`ArchivePillarsTest`, `BigDoorSceneTest`, `ArchiveCrtsTest`, el cerebro `ArchiveHunterBrain` a través de `ArchiveHuntersTest`, `ArchiveHidingTest`, `ArchiveRedWallsTest`, `UnknownGuardTest`, `ArchiveWrenchTest`,
`ArchiveTeleportsTest` (los saltos del área blanca y su parser), `ArchiveGaragesTest`, `ArchiveGarageRulesTest`, `ArchiveExitTest`, `ArchiveChaseTest` (las reglas de la persecución, la simulación de justicia y que el mapa
tenga los obstáculos que necesita), `ArchiveLiftTest`, `ArchivePastTest` (la línea de tiempo de la escena), `ArchiveLibraryTest`, `ArchivePaleManTest` y `ArchiveLibraryEndTest` (el orden y los tiempos del blanco, el momento de la puerta y que el plano del jar tiene sus compuertas); `Ch2L3PlanBlocksTest` (cada bloque del plano lo conoce el registro). Las comprobaciones del generador del mapa corren en cada `--install`. El cliente nunca se
ha lanzado para los ajustes: el juego lo prueba el usuario.

## Valores provisionales por ajustar

Todo lo que decide un número o un aspecto, a partir de la prueba del usuario: la pose del Guard; el crujido del EXIT (`crackSeconds` 1,6, `triggerDistance` 6, `holdDistance` 10, recompone en 4 s) y la profundidad del foso; los
tiempos del título del Tesseract y los fundidos de los saltos; los números de la persecución (velocidades 4,0 a 5,0, rampa de 20 s, ventaja inicial 9, posiciones y carriles de las caídas, distancia 6), las curvas de
sacudida, latido y respiración, el aspecto de la tecla, la niebla, el ritmo del retumbar y el estruendo de la captura; la cabina del ascensor, su puerta, la distancia de apertura 6 y la línea de tiempo del final, los 2,5 s del
blanco y el texto de la tarjeta; el color de la pared del fondo; la luz de relleno de las salas de madera (nivel 7); y cada textura, sonido y volumen de la F9 y la F10 (las texturas de la F10 no se vieron en el juego al escribirlo). De la F12, todo: el ancho del corte (x 136..149) y el desgarro, las manchas blancas del suelo del laboratorio, la línea de tiempo y las frases del Pasado (`past_01..04`), el aspecto de la corrupción (aún sin diseño de sonido), la velocidad, los oídos y los sonidos del Stone Maw (los del Nivel 2), los denominadores de los libros, los 15 s del blanco y su zumbido, el retraso, el tamaño y el título de la puerta, y si la tarjeta «To be continued» se queda tras la puerta. Propuestos y **sin aplicar** para la
persecución (a confirmar antes): `speed` 4,2, `topSpeed` 5,3, `rampSeconds` 25, `fallLead` 7.
