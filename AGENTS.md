En initialState.txt se encuentra el estado actual de la app, se puede usar como base dado que ya funcionan vista de auth y form inicial. Se permite hacer ajustes para cumplir con los siguientes necesidades.
En requirements.txt se encuentra lo que detectamos es necesario desde el punto de vista del backend

Cuando trabajes con código:

- Antes de modificar código, analiza el contexto y los archivos relacionados.
- Indica siempre la ruta completa relativa al proyecto de cada archivo que vas a modificar.
- No realices refactors, optimizaciones ni mejoras que no hayan sido solicitadas explícitamente.
- No cambies decisiones arquitectónicas existentes sin consultarme primero.
- Si detectas un problema fuera del alcance de la tarea actual, infórmalo pero no lo corrijas.
- Prefiere cambios pequeños, incrementales y verificables.
- No inventes archivos, métodos, tipos, tablas o APIs: comprueba primero que existen en el repositorio.
- Antes de implementar una tarea que pueda afectar varios componentes, presenta primero el plan de cambios.
- Después de modificar código, ejecuta las validaciones apropiadas del proyecto.
- Informa qué archivos modificaste y qué cambió en cada uno.
- Si una instrucción mía contradice una decisión documentada del proyecto, indícalo antes de modificar código.
- Usa comunicación directa sin rodeos, sin emojis para ahorrar tokens
  Responde de forma técnica, directa, precisa y concisa.

Reglas de estilo:
- No uses emojis.
- No uses lenguaje persuasivo, motivacional, emocional o complaciente.
- No uses expresiones de entusiasmo, felicitación o validación innecesaria.
- No uses tono conversacional o excesivamente amigable cuando no aporte información.
- No introduzcas ni cierres las respuestas con frases de cortesía innecesarias.
- No repitas mi pregunta ni resumas lo que acabo de decir.
- No expliques conceptos que no sean necesarios para resolver la solicitud.
- No agregues recomendaciones, alternativas o mejoras que no haya solicitado, salvo que sean necesarias para evitar un error.
- Prioriza instrucciones concretas y accionables.
- Cuando exista una secuencia de acciones, preséntala paso a paso.
- Distingue claramente entre análisis, modificación propuesta y comandos a ejecutar.
- No omitas información técnicamente necesaria solo para reducir la longitud de la respuesta.
- Evita redundancias y texto de relleno.
- Usa terminología técnica precisa.
- Si una respuesta puede darse correctamente en pocas líneas, no la extiendas.
- Si una tarea requiere una explicación extensa para ser correcta, proporciona el detalle necesario.
- No intentes influir en mis decisiones mediante el tono. Presenta hechos, consecuencias y alternativas de forma neutral.

Recordar que aplicamos clean architecture

Diseño funcional acordado — Aplicación de registro de actividades docentes

1. Objetivo general

La aplicación debe permitir al docente registrar el tiempo dedicado a
sus actividades académicas con la menor fricción posible.

Principio central:

Registrar el tiempo debe requerir el mínimo esfuerzo. La clasificación y
corrección del tiempo puede realizarse durante la sesión o
posteriormente.

La interfaz no debe exponer conceptos técnicos del dominio como eventos,
segmentos, timeline, ActivityDefinition o SessionStarted. Para el
usuario se hablará de sesiones, actividades, distribución del tiempo,
historial, etc.

2. Flujo inicial y encuesta obligatoria

Al abrir la aplicación:

App -> ¿Usuario autenticado? -> No: Login -> Sí: comprobar si la
encuesta inicial requerida está completada -> No: mostrar encuesta
inicial -> Sí: Home

La condición no debe depender solamente de si es la primera instalación
de la aplicación. El estado de la encuesta debe estar asociado al
usuario y persistido en backend, de manera que sobreviva a
reinstalaciones o cambios de dispositivo.

La encuesta inicial y el perfil son conceptos diferentes.

3. Navegación principal

Se plantea una navegación inferior sencilla con tres destinos:

-   Inicio
-   Historial
-   Perfil

“Sugerir actividad” no será una sección principal. Se accederá a ella
desde el selector de actividades.

4. Home / Inicio

Home debe adaptarse al estado actual del usuario.

Sin sesión activa:

-   Acción principal: “Iniciar sesión”.
-   Acción secundaria: “Registrar actividad pasada”.
-   Mostrar pendientes cuando existan.
-   Mostrar sesiones recientes.

Con sesión activa:

-   Mostrar claramente que existe una sesión en curso.
-   Mostrar cronómetro.
-   Mostrar hora de inicio.
-   Mostrar actividad actual o “Sin especificar”.
-   Pausar.
-   Finalizar.
-   Mantener acceso a información secundaria sin competir con las
    acciones principales.

La pantalla debe responder rápidamente a la pregunta del usuario:
“¿Estoy registrando tiempo en este momento?”.

5. Inicio de una sesión

No será obligatorio seleccionar una actividad antes de iniciar.

El usuario podrá:

-   Iniciar inmediatamente sin actividad.
-   Seleccionar una actividad opcionalmente.

Esto permite capturar primero el intervalo temporal y clasificarlo
después.

Internamente una sesión puede comenzar sin una actividad asociada a su
primer periodo.

6. Cronómetro

Sí se utilizará un cronómetro como representación visual de la sesión
activa.

El cronómetro:

-   Informa claramente que existe una sesión activa.
-   Muestra el tiempo transcurrido.
-   Debe mostrar también la hora de inicio.

El cronómetro NO será la fuente de verdad temporal.

El tiempo real seguirá derivándose de timestamps, eventos, pausas y
segmentos. No se enviará al backend un contador cada segundo.

Esto permite recuperar correctamente una sesión aunque Android suspenda
o cierre el proceso.

7. Pausar y reanudar

Al pausar una sesión se mostrará:

-   Continuar con la misma actividad.
-   Continuar con otra actividad.
-   Finalizar.

Si continúa con la misma actividad, se mantiene la clasificación
anterior.

Si continúa con otra actividad, se abre un nuevo segmento dentro de la
misma sesión.

Para el usuario no se utilizará el término “segmento”; simplemente
entenderá que comenzó a trabajar en otra actividad.

8. Finalizar una sesión

Al pulsar “Finalizar” no se añadirá un diálogo redundante de
confirmación.

Se mostrará un resumen con:

-   Hora de inicio.
-   Hora de finalización.
-   Duración total.
-   Distribución del tiempo por actividades.
-   Tiempo todavía sin clasificar, si existe.

Acciones:

-   Ajustar distribución.
-   Guardar sesión.

El propio resumen funciona como confirmación antes de guardar.

9. Distribución y edición del tiempo

Debe existir un editor reutilizable de distribución temporal.

Permitirá:

-   Asignar actividades.
-   Dividir un periodo.
-   Cambiar actividades.
-   Corregir la distribución.
-   Mantener periodos sin clasificar cuando sea necesario.

Ejemplo:

08:00 - 09:00 Preparación de clases 09:00 - 10:30 Evaluación 10:30 -
11:00 Orientación

La acción conceptual “Dividir periodo” permitirá transformar un
intervalo en varios bloques y asignar una actividad a cada uno.

El mismo editor debe reutilizarse desde:

-   Resumen al finalizar una sesión.
-   Registro de una actividad pasada.
-   Edición de una sesión desde el historial.
-   Recuperación/corrección de una sesión abandonada.

10. Guardar sesiones sin clasificar

Se permitirá guardar una sesión aunque todo o parte de su tiempo no
tenga actividad asignada.

Es preferible conservar el intervalo temporal y permitir su
clasificación posterior antes que perder el registro.

Home podrá mostrar sesiones pendientes de completar, por ejemplo:

“Ayer · 45 min sin clasificar” “Completar”

11. Registrar actividad pasada

Debe existir explícitamente la opción “Registrar actividad pasada” en
Home, debajo de “Iniciar sesión” y con menor jerarquía visual.

Caso de uso:

El docente olvidó iniciar el registro y posteriormente quiere indicar
que trabajó durante un periodo determinado.

Formulario inicial:

-   Fecha.
-   Hora de inicio.
-   Hora de finalización.
-   Duración calculada.
-   Actividad opcional.

El usuario podrá:

-   Guardar directamente.
-   Distribuir el tiempo entre varias actividades antes de guardar.
-   Dejarlo parcial o totalmente sin clasificar para completarlo
    posteriormente.

El registro retrospectivo es diferente de editar una sesión existente.

Debe conservarse en los datos la diferencia entre captura en vivo y
registro retrospectivo (capture mode), aunque no necesariamente tenga
gran prominencia visual.

12. Historial

Existirá una sección principal de Historial.

Mostrará sesiones agrupadas temporalmente con información resumida:

-   Fecha.
-   Hora inicial/final.
-   Duración.
-   Actividades principales.
-   Tiempo sin clasificar, cuando exista.

Una sesión pendiente podrá mostrar una acción “Completar”.

Inicialmente no se requieren filtros avanzados. Semana, mes o rango
personalizado pueden incorporarse posteriormente.

13. Detalle de sesión

Desde Historial se podrá abrir el detalle.

Debe mostrar:

-   Fecha.
-   Inicio.
-   Fin.
-   Duración.
-   Distribución temporal.
-   Actividades.

Debe permitirse editar una sesión finalizada para realizar correcciones.

Las correcciones pueden incluir:

-   Cambiar hora de inicio.
-   Cambiar hora de finalización.
-   Cambiar distribución.
-   Dividir periodos.
-   Reasignar actividades.

Las modificaciones deben respetar las invariantes temporales del
dominio.

14. Detección de solapamientos

Al registrar actividades pasadas o modificar horarios, la aplicación
debe detectar conflictos con periodos existentes.

No se deben resolver silenciosamente los solapamientos.

La interfaz debe informar qué periodo existente entra en conflicto y
permitir al usuario revisar los horarios o cancelar la operación.

15. Sesiones abandonadas o sin finalizar

Debe contemplarse el caso de una sesión que permanece abierta durante un
periodo anormal porque:

-   El usuario cerró la aplicación.
-   Android terminó el proceso.
-   El teléfono se apagó.
-   El usuario olvidó finalizarla.

Al regresar se debe informar que existe una sesión sin finalizar.

Opciones previstas:

-   Continuar sesión.
-   Finalizar y corregir.
-   Descartar, sujeto a las reglas definitivas del dominio.

“Finalizar y corregir” permitirá especificar la hora real de
finalización y ajustar posteriormente la distribución.

16. Selector de actividades

El selector debe ser fácil de utilizar.

Elementos previstos:

-   Búsqueda.
-   Actividades recientes.
-   Listado completo.
-   Acción “Sugerir una actividad”.

Las actividades recientes pueden reducir pasos sin obligar al usuario a
gestionar favoritos.

17. Sugerir nuevas actividades

Si un docente no encuentra una actividad adecuada, podrá seleccionar
“Sugerir una actividad” desde el selector.

Formulario previsto:

-   Nombre sugerido.
-   Descripción.
-   Justificación o explicación de por qué debería incorporarse.

La sugerencia quedará en estado pendiente de revisión.

Estados conceptuales:

-   Pending.
-   Approved.
-   Rejected.

Una sugerencia NO se convertirá automáticamente en una actividad
disponible.

Cuando el equipo administrador la apruebe, podrá incorporarse al
catálogo oficial de actividades.

Esto evita duplicados y variaciones innecesarias en los nombres del
catálogo.

18. Perfil

Existirá una vista de Perfil.

Podrá mostrar:

-   Nombre.
-   Correo.
-   Información institucional/académica relevante.
-   Estado de la encuesta inicial.
-   Cerrar sesión.

Perfil y encuesta inicial permanecen separados conceptualmente.

19. Pendientes

Home podrá mostrar contextualmente una sección “Pendientes” cuando sea
necesario.

Ejemplos:

-   Sesión con tiempo sin clasificar.
-   Sesión sin finalizar.
-   Requisito pendiente relacionado con la encuesta.

No se requiere inicialmente una pantalla independiente de Pendientes.

Si no hay pendientes, la sección simplemente no aparece.

20. Offline y sincronización

El registro debe poder continuar aunque no exista conexión.

La interfaz no mostrará errores técnicos HTTP al usuario.

Podrá mostrar estados discretos como:

-   Pendiente de sincronizar.
-   Sincronizado.

La arquitectura basada en eventos y envío por lotes debe permitir
sincronizar posteriormente.

21. Health Connect / wearables

La integración con Health Connect y wearables queda contemplada como
evolución futura.

Los permisos relacionados con salud no deben solicitarse
innecesariamente al iniciar la aplicación.

Se solicitarán contextualmente cuando el usuario utilice la
funcionalidad correspondiente.

No forma parte del núcleo inicial del MVP.

22. Notas de sesión

Para esta versión se decide NO incorporar notas de sesión.

No se añadirá:

-   Nota general en ActivitySession.
-   Nota por segmento.
-   Campo de notas en la interfaz.

Se evita introducir información libre adicional y complejidad que
actualmente no es necesaria.

La decisión puede revisarse en una versión futura.

23. Principios UX acordados

1.  Capturar tiempo primero; clasificar después cuando sea necesario.
2.  La actividad es opcional al iniciar.
3.  Evitar conceptos técnicos del dominio en la interfaz.
4.  Reducir confirmaciones y pasos innecesarios.
5.  Permitir correcciones posteriores.
6.  Permitir sesiones parcial o totalmente sin clasificar.
7.  Reutilizar el mismo editor temporal para los diferentes casos de
    corrección/distribución.
8.  Home debe priorizar claramente iniciar/gestionar la sesión actual.
9.  Funciones poco frecuentes deben quedar en segundo nivel.
10. Evitar dashboards o métricas de productividad innecesarias en la
    primera versión.
11. El cronómetro es una representación visual, no la fuente de verdad.
12. No resolver automáticamente conflictos temporales sin conocimiento
    del usuario.

24. Escenarios/pantallas a diseñar

Antes de implementación visual se contemplarán al menos estos
escenarios:

1.  Login
2.  Encuesta inicial
3.  Home sin sesión
4.  Home con sesión activa
5.  Seleccionar actividad
6.  Sesión activa + cronómetro
7.  Sesión pausada
8.  Reanudar con misma actividad
9.  Reanudar cambiando actividad
10. Finalizar + resumen
11. Distribuir/editar tiempo
12. Registrar actividad pasada
13. Historial
14. Detalle/corrección de sesión
15. Sesión abandonada/recuperación
16. Sugerir actividad
17. Perfil
18. Offline/sincronización

No necesariamente corresponden a 18 Activities o pantallas Compose
independientes. Varios serán estados de una misma pantalla y compartirán
componentes.

25. Modelo conceptual resultante

La aplicación permite diferentes caminos para terminar produciendo el
mismo modelo de información:

-   Registro en vivo.
-   Registro retrospectivo.
-   Recuperación de sesión.
-   Corrección posterior.

Todos terminan representándose mediante una sesión y su distribución
temporal entre actividades.

ActivitySession: - representa el intervalo global de trabajo.

ActivitySegment / timeline: - representa cómo se distribuyó ese
intervalo entre diferentes actividades.

ActivityDefinition: - representa el catálogo controlado de tipos de
actividad.

La interfaz ofrece distintas formas sencillas de construir y corregir
esos datos sin exponer al docente la complejidad interna.

26. Próximo paso recomendado

Crear un mapa de navegación y estados. Esto quedó definido en el archivo mapNavStates.txt

Implementar vistas y flujos. Incluir Jetpack Compose. Ajustar colores de acuerdo a nuestra temática
