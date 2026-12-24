# Capítulo 2, Nivel 4 (el Nivel Final)

*[English version](../../en/chapter2/level-4.md) · [Todas las páginas](../README.md)*

El último nivel del Capítulo 2 es el Muelle de Carga en 1997 y lo que hay debajo: las oficinas, el muelle y su almacén, las dos peleas con el director, la
casa de Rowan en un búnker, el pasillo de los supervivientes, la cámara de conservación y el estudio donde espera Pale Man 14. Se construyó en las fases 0 a
10 en la rama `chapter-2/level-4` (desde `chapter-2/level-3`). **Cómo está: cerrado.** El nivel se jugó de principio a fin sin errores (2026-12-23); el final del juego, que empieza tras su
última pelea, tiene sus cuatro partes (ver *El final*) y salió en la 2.1-beta.

Su código está en `daio7771.everytunnel.chapter2.level4` (`core`, Kotlin puro con pruebas, y `platform`; las clases del cliente están en `src/client`). La
cabecera KDoc de cada archivo es su descripción más precisa.

## Cómo se llega

Por la puerta del Nivel Final al acabar el [Nivel 3](level-3.md) (`platform.Ch2L4.enter`), o con `/et ch2 l4 enter`. El nivel se construye si no lo está, se
vacían los bolsillos, el aguante, la sed y la batería quedan como dice `level.json` (`start`) y el jugador aparece en las oficinas. Mientras se juega valen
las reglas de linterna y ruido (`rules`).

## El estado, los contadores y la partida guardada

`core.Ch2L4State` sigue la ruta (oficinas, muelle, director, búnker, estudio). Lo que ha hecho el jugador se guarda en **contadores** (`core.Ch2L4Tasks`)
dentro de la foto del punto de control (`core.Ch2L4Snapshot`), y **el mundo sigue a los contadores**: lámparas, puertas, objetos y cazadores se ponen como
toca cada vez que el nivel empieza (tras una muerte, CONTINUAR, un salto o `build rebuild`). Puntos de control (`level.json`): `start`, `before_director`,
`cabin`, `director_down`, `rematch`, `director_dead`, `bunker_entry`, `cp_studio`, `cp_exit`.

## La ruta

Un panel de objetivo dice qué toca y una flecha azul flota encima (`core.Ch2L4Objectives`, `core.Ch2L4Guide`).

1. **La luz.** Hay tres fusibles por el muelle y el almacén; con los tres en la caja de fusibles se encienden las lámparas.
2. **La cinta.** La grabadora de la mesa del gerente pone la llamada de emergencia. Solo se oye cerca de ella, y sigue corriendo si el jugador se aleja.
3. **El último envío.** Sellar las fugas químicas, enganchar contenedores que pesen justo el objetivo (`level.json` `cargo`) y comprobar la carga en el panel
   de la grúa.
4. **La lista de tareas** del terminal del gerente. Al marcar la última casilla entra el director (una cinemática en primera persona; el jugador es mudo).
5. **La huida** hasta la cabina de control, que es segura.
6. **El director** (`platform.Ch2L4Director`). Es ciego: caza por el ruido, y un corte mata. Se le vence llevándolo bajo los contenedores enganchados y
   soltándoselos encima.
7. **Las escaleras y su regreso** (`platform.Ch2L4Rematch`). El búnker se abre, se apagan las luces y vuelve con una llave inglesa. Un extintor de la pared
   lo ciega; solo entonces, y solo por la espalda, le hace daño la tubería. Cada golpe quita para siempre la mitad de la vida máxima: el segundo mata.
8. **La casa de Rowan** (`platform.Ch2L4House`), cinco salas en orden fijo: el recibidor; la cocina (gas: encontrar el volante en un armario, cerrar la
   válvula y encender la ventilación); el comedor (moverse con los ojos de los retratos cerrados, quedarse quieto cuando se abren); el salón (el suelo cede:
   cruzar por los muebles); el dormitorio (de cuatro radios, elegir la más aguda; tras morir dos veces la flecha la señala).
9. **El pasillo de los supervivientes**, donde los antiguos trabajadores solo miran, y **la cámara de conservación**, con la cápsula rota y notas sueltas.
10. **El estudio** (`platform.Ch2L4Boss`). El guarda 14 se convierte en Pale Man 14 mientras Rowan habla por los altavoces de la pared. Una escopeta y un
    cartucho del suelo cada vez; solo cuenta el disparo en la gema de su espalda. Una embestida esquivada contra un pilar lo aturde; a la mitad se enfurece.
    Dos golpes matan al jugador y la pelea vuelve a empezar desde la puerta.

Todos los números de las peleas y las trampas están en `level.json` (`director`, `rematch`, `house`, `boss`).

## El final, parte 1: la salida

Al morir Pale Man 14, `platform.Ch2L4Exit` pone una escena en primera persona de unos 50 segundos (tiempos y sitios: `core.Ch2L4ExitScript`). Amanece, el
portón del garaje del muelle 1 sube y aparece un patio de policía vallado; el jugador sale y ve cómo detienen a Rowan: manos arriba, esposado, pasa por
delante con la cabeza baja sin mirarle y se lo llevan en coche, que gira en el cruce de más allá de la
puerta y se pierde hacia el oeste (lo mueve el cliente, al compás de la cámara). Nadie habla (solo estática de la radio policial). Se salta **manteniendo** la tecla de salto.
Acaba con el jugador en el patio, en el punto de control `cp_exit`; salir del juego antes hace que vuelva a sonar. El patio forma parte del mapa
(`layout.json`, `yard`) tras su propia compuerta, `garage_night`, que solo abre el final. El coche patrulla es `tools/entity/chapter2/police_car.py`; el
motor, el coche y los pájaros son grabaciones CC0 (`SOURCES.md`).

## El final, parte 2: los periódicos

Justo después, `platform.Ch2L4News` pone una escena de unos 43 segundos dibujada sobre la pantalla (`client.Ch2L4NewsView`; tiempos y
cámara: `core.Ch2L4NewsScript`; la mesa en perspectiva, cómo se doblan las páginas, luz, sombras y enfoque: `core.Ch2L4NewsStage`). Tres portadas de The Daily News caen sobre una mesa bajo una lámpara: Noname cerrada para siempre, una fortuna
para el superviviente y, en la esquina de una página sobre una feria, el tapiado de los túneles. Un narrador resume cada una (voz de IA,
ElevenLabs, `ch2_l4_voices.py --news <carpeta>`), con subtítulos. Se salta manteniendo saltar; hasta que se ha visto o saltado, al entrar al nivel
vuelve a ponerse. Las portadas (inglés y español, con el relleno difuminado) y la mesa las hace `tools/gui/chapter2/news_art.py`: se ven como Minecraft: las fotos y la mesa son
escenas de bloques (`news_scenes.py`, dibujadas por `news_trace.py`; necesita `numba`) y la letra es una fuente de píxeles (`pixel_font.py`). Acaba en negro.

## El final, parte 3: la emisión

Tras los periódicos, `platform.Ch2L4Origins` pone un avance de unos 14 segundos de The Origins: Masterface, en directo en noviembre de 1993, con la
imagen de un televisor de ese año y sin bandas de cine (`client.Ch2L4OriginsView`; tiempos: `core.Ch2L4OriginsScript`; la imagen:
`core.Ch2L4OriginsStage`). Negro con un reloj y un zumbido, un interruptor, la cámara se acerca mientras él no se mueve, dos frases (voz de IA con
un efecto de emisión escrito en Python, `ch2_l4_voices.py --origins <carpeta>`, con subtítulos), la máscara se ladea, negro, y el título con su
«Próximamente». Los sonidos son una sola pista (`ch2_l4_sfx.py`, `origins_bed`). Las imágenes son las capas del póster del autor, reducidas por
`tools/gui/chapter2/origins_art.py <carpeta>`. Se salta y se recuerda como los periódicos (`Ch2L4EndingPart`).

De la muerte del jefe a la emisión la pantalla se queda en negro entre una escena y otra (`SceneCurtain`), y el mundo calla bajo las dos escenas
dibujadas (`WorldHush`).

## El final, parte 4: los créditos

Tras la emisión el servidor da la partida por terminada (desaparece CONTINUAR, como al acabar el capítulo 1) y el cliente pone los créditos
(`client.Ch2L4CreditsScreen`; los tiempos en `core.Ch2L4CreditsScript`; los trazos, la cámara y el polvo en `core.Ch2L4CreditsChalk`, que dibuja
`client.Ch2L4CreditsPen`). Su canción (`music.ch2l4.credits`, 4:18, al volumen de la música) empieza con ellos y acaba sobre la puerta sellada; después, en
silencio, los golpes: 4:26 en total. La canción la compuso Claude en código con sonidos CC0, dirigida por el autor
(`tools/sounds/common/own/SOURCES.md`). Recogen la manera de los del capítulo 1: sobre negro, dibujos de línea en
tiza que se trazan solos y después toman sus colores, los de los personajes y bloques del mod. Por orden: la apertura en la boca de un túnel; ocho
pantallas, cada una con un dibujo a un lado y, al otro, su título escribiéndose y sus frases una a una; con qué se ha hecho el juego; las gracias; y
la puerta sellada, a la que alguien llama tres veces. Cada dibujo tiene una capa detrás y otra delante que se deslizan al moverse la cámara, y
entre un dibujo y el siguiente la tiza se desprende en polvo que se junta en el nuevo. Los trazos (`credits/ch2.json`) y las imágenes de color
(`textures/gui/ch2_credits/`) los escribe `tools/gui/chapter2/credits_art.py`. Se saltan manteniendo la tecla de salto. Luego, el menú principal y
la ventana de gracias del capítulo 2 (`client.Ch2L4ThanksScreen`); la del capítulo 1 es otra. Los textos son `every_tunnel.ch2.credits.*`.

## Salir a mitad del final

Cada parte se recuerda cuando se ha visto o saltado (los contadores `arrest`, `news`, `origins` y `credits` de la copia del checkpoint). Si se
sale del juego durante una de las tres primeras, al volver se repite esa parte desde el principio. Los créditos cuentan en cuanto empiezan: la
partida queda terminada aunque se salga antes de que acaben.

## Luz y sonido

El nivel está en penumbra: la luz de relleno invisible es baja en todas partes (`layout.json`, el `light` de cada estilo), y el muelle y el almacén reciben
algo más con los fusibles puestos (`platform.Ch2L4Build`). La linterna y las lámparas hacen el resto.

Cada zona tiene su ambiente; solo hay música en la huida, la trampa de los retratos y la pelea con Pale Man 14 (`core.Ch2L4Soundscape`), y baja mientras
habla Rowan. La motosierra del director es un bucle que le sigue (`client.Ch2L4SawSound`). Los sonidos salen de `tools/sounds/chapter2/`: `ch2_l4_audio.py`
(ambientes y música, sintetizados), `ch2_l4_sfx.py` (efectos de grabaciones libres, anotadas en `tools/sounds/common/cc0/SOURCES.md`) y `ch2_l4_voices.py`
(las voces de IA del director y de Rowan, las del narrador y la emisión del final, y la llamada de emergencia del autor).

## Mapa y datos

El mapa se genera: `python3 tools/map/chapter2/ch2l4/generate.py --install` escribe `map.json` y `anchors.json` en `data/every_tunnel/ch2/l4/` a partir de
`layout.json` y `level.py`; `level.json` se edita a mano. El nivel se construye en (1024, 64, 1792). Tras cambiar el mapa, `/et ch2 l4 build rebuild`.

## Comandos de depuración (solo en jars de pruebas)

| Comando (tras `/et ch2 l4`) | Qué hace |
|---|---|
| `enter` | Empieza el nivel |
| `build`, `build rebuild` | Construye el nivel, o lo borra y lo vuelve a construir |
| `tp <anchor>` | Lleva a un sitio sin empezar el nivel |
| `state`, `checkpoint`, `checkpoint take <id>`, `tasks`, `tasks reset` | Muestra o cambia el progreso |
| `skip`, `skip <parte>` | Salta la parte actual, o va a una (`fuses`, `tape`, `cargo`, `tasklist`, `run`, `director`, `scare`, `rematch`, `stairs`, `gas`, `portraits`, `floor`, `radios`, `survivors`, `chamber`, `boss_intro`, `boss_1`, `boss_2`); `skip ending` te deja justo tras la muerte de Pale Man 14: se ve el final entero |
| `scene <nombre>` | Pone una cinemática: `meeting`, `scare`, `director_death`, `boss_intro`, `boss_death`, `exit` (el final), `news` (sus periódicos), `origins` (la emisión), `credits` (los créditos) |
| `director spawn\|reset\|down\|rematch`, `boss` | Empieza o acaba una pelea |
| `door open\|shut` | La puerta industrial del muelle |
