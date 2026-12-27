# Trazabilidad de requisitos

Correspondencia entre el documento de requisitos original («Borrador programa
expedientes GEEX», 60 páginas) y las fases del plan de desarrollo. Las páginas
se refieren a ese documento.

**Estado:** ✅ hecho · 🟡 parcial (la base está, el resto llega en la fase indicada) · ⬜ pendiente

## Objetivos generales (págs. 1-2)

| Objetivo | Fase | Estado |
|---|---|---|
| Automatización de procesos y tareas | 2-3 | ⬜ |
| Gestión documental de los expedientes | 2 | ⬜ |
| Gestión eficaz de los plazos procesales | 0 (calendario) · 1-2 | 🟡 (motor de plazos ✅: días hábiles y naturales, meses y años de fecha a fecha, prórroga al primer hábil, calendario del despacho; requerimientos y recursos, fase 2) |
| Comunicación con el cliente (app, avisos, correos, chat, pagos) | 6-7 | ⬜ |
| Explotación comercial / venta cruzada (campañas) | 6 | ⬜ |
| Cumplimiento en protección de datos (LOPD/RGPD) | 0 (auditoría, aislamiento) · 1 · 6-7 | 🟡 |
| Cumplimiento del registro de jornada de los empleados | 8 | ⬜ |
| App propia para el cliente | 7-8 | ⬜ |

## Pantalla de inicio (pág. 3)

| Requisito | Fase | Estado |
|---|---|---|
| Los 24 apartados visibles «a golpe de vista» en la primera página | 0 | ✅ |
| El apartado en el que se trabaja siempre visible arriba (pág. 4) | 0 | ✅ |

## 1. Contactos (págs. 4-27)

| Requisito | Fase | Estado |
|---|---|---|
| Listado sin paginar, con buscador y filtros por cada columna; columnas configurables | 1 | ✅ (también residencia actual, caducidad, siguiente residencia, estado de la renovación y fecha de la nacionalidad; filtro por mes y año de caducidad) |
| Índice de 16 pestañas siempre visible a la izquierda de la ficha | 1 | ✅ (los apartados de otras fases se ven y explican qué tendrán; selector en móvil) |
| Anverso y reverso de la tarjeta de residencia / pasaporte (jpg o pdf) | 1 | ✅ (JPG, PNG, WebP o PDF, hasta 10 MB; el tipo se comprueba por el contenido) |
| Datos genéricos: tipo de persona, código y fecha de alta automáticos, residente, género, tipo de cliente, nombre y dos apellidos, DOI, régimen, nacionalidad, nacimiento, padres, estado civil, procedencia, hijos | 1 | ✅ (el cliente puede ser persona jurídica; DNI, NIE y NIF con su letra de control) |
| Usuario de acceso del cliente creado al dar de alta | 7 | ⬜ |
| Medios de contacto múltiples con observaciones; dirección de empadronamiento por defecto; teléfono y correo obligatorios | 1 | ✅ (el enlace directo a WhatsApp y el envío de correo desde la ficha llegan con las fases 6-7) |
| Listados y exportación a Excel/PDF por nombre, DOI, tipo, teléfono, correo, nacionalidad, régimen, mes/año de nacionalidad y renovación, procedencia | 1 | ✅ (Excel y PDF con las columnas de la pantalla, auditado y con permiso propio; mes/año de renovación en Contactos y Renovaciones, mes/año de nacionalidad en Nacionalidades) |
| Imprimir la carátula del cliente / expediente (plantilla Word) | 6 | ⬜ |
| Contactos vinculados con parentesco obligatorio (10 supuestos) | 1 | ✅ (parentesco obligatorio; «Otros familiares» con detalle; visible desde las dos fichas) |
| Notas con fecha y usuario automáticos | 1 | ✅ |
| Tareas del cliente | 3 | ⬜ |
| Avisos estandarizados al cliente (SMS / app) con constancia de lectura | 6 | ⬜ |
| Documentos con carpetas de clasificación; LOPD y consentimiento obligatorios | 2 | 🟡 (LOPD ✅ con historial e impreso firmado; el bloqueo al cerrar un expediente y las carpetas, fase 2) |
| Expedientes del cliente e inicio de expediente con sus datos precargados | 2 | ⬜ |
| Facturación desde el contacto (provisión de fondos, suplidos, honorarios) | 5 | ⬜ |
| Residencia: fechas, aviso de renovación 90 / 60 días según régimen, 90 días tras la caducidad, histórico | 1 | ✅ (tarjeta vigente, concesión, caducidad, siguiente residencia, histórico; aviso y plazo legal por régimen con su artículo; «Renovación presentada» y «Renovación concedida») |
| Nacionalidad: supuesto (10/5/2/1 años), fecha calculada, segundo apellido | 1 | ✅ (inicio de la residencia legal tomado de Residencia; fecha y aviso calculados por supuesto) |
| Correo bilingüe (español + idioma del cliente) | 6 | ⬜ |
| Chat privado (no WhatsApp) registrado | 7 | ⬜ |
| Difusión masiva | 6 | ⬜ |
| Firma remota de documentos | 6 | ⬜ |
| Plantilla LOPD firmada en la ficha | 6 | ⬜ |

## 2. Expedientes (págs. 28-43)

| Requisito | Fase | Estado |
|---|---|---|
| Listado con las columnas y filtros indicados; botón de alta arriba a la derecha | 2 | ⬜ |
| Editar, cerrar o borrar; borrar no afecta a la ficha del cliente | 2 | ⬜ |
| Índice izquierdo: General, Estado, Documentos, Tareas, Seguimiento, Facturación, Resolución | 2 | ⬜ |
| General: referencia automática, nº de Extranjería, tipo de expediente, trámite, procedimiento, descripción, rol | 2 | ⬜ (listas ✅) |
| Estado: 14 estados; requerido → Requerimientos; resuelto → estadística de éxito | 2 | ⬜ |
| No se puede cerrar sin hoja de encargo, mandato y LOPD firmados | 2 | ⬜ |
| Check list por trámite; sin los documentos obligatorios no se puede presentar | 2 | ⬜ |
| Fecha de caducidad de cada documento y avisos | 2 | ⬜ |
| Carpetas: check list, comunicaciones, correos, notificaciones (requerimientos, resoluciones), mandato, encargo, LOPD, suplidos, otros | 2 | ⬜ |
| Reglas automáticas de tareas entre usuarios | 3 | ⬜ |
| Seguimiento: fechas clave, 10 días hábiles del requerimiento, 30 días naturales del recurso, actuaciones predefinidas | 2 | ⬜ (calendario laboral ✅, actuaciones ✅) |
| Facturación del expediente con gráfico de cobro | 5 | ⬜ |

## 3-25. Apartados generales (págs. 43-60)

| Apartado | Fase | Estado |
|---|---|---|
| 3. Documentos: listado cronológico con caducidad | 2 | ⬜ |
| 4. Tareas: listado por usuario y estado; tareas básicas | 3 | ⬜ (tipos de tarea ✅) |
| 5. Seguimientos | 2 | ⬜ |
| 6. Requerimientos: tipo, notificación, días hábiles o naturales, fecha límite, avisos | 2 | ⬜ |
| 7. Recursos: tipo, organismo, fechas, plazo, resultado | 2 | ⬜ |
| 8. Renovaciones: listado por mes/año y avisos masivos | 1 · 6 | 🟡 (listado por mes/año de caducidad, estado y días al siguiente paso ✅; avisos masivos, fase 6) |
| 9. Nacionalidades: listado y aviso automático | 1 · 6 | 🟡 (listado por mes/año y estado ✅; aviso automático al cliente, fase 6) |
| 10. Agenda común, sincronizada con Outlook/Google; citas online | 3 · 7 · 8 | ⬜ |
| 11. Facturación: honorarios, provisiones, suplidos, gastos, abonos; cobrado / parcial / pendiente; exportación | 5 | ⬜ |
| 12. Check list de trámites (también visible en la app del cliente) | 2 · 7 | ⬜ |
| 13. Colaboradores: procedencia, expedientes aportados, comisiones y liquidación mensual | 5 | ⬜ |
| 14. Plantillas / escritos sin papel; campañas | 6 | ⬜ |
| 15. Honorarios predefinidos con descuentos | 5 | ⬜ |
| 16. Informes | 5 | ⬜ |
| 17. **Configuración**: totalmente parametrizable; datos del despacho; permisos de cada usuario | **0** · 1 | ✅ datos, usuarios, roles y permisos, listas desplegables, calendario, auditoría; campos personalizados y reglas de plazos (fase 1) |
| 18. Enlaces a webs oficiales | 3 | ⬜ |
| 19. Avisos al cliente por reglas | 6 | ⬜ |
| 20. Mail desde el programa, eligiendo el destinatario | 6 | ⬜ |
| 21. Chat / WhatsApp | 7 · 8 | ⬜ |
| 22. Área de clientes: datos, expedientes, documentos compartidos, pagos, bloqueo por impago, consentimientos | 7 | ⬜ |
| 23. App | 8 | ⬜ |
| 24. @Firma | 6 | ⬜ |
| 25. **Plazos**: caducidad de tarjetas (fundamental), documentos, requerimientos, recursos, renovaciones, nacionalidad, envíos a Extranjería | 1-2 | 🟡 (renovaciones y nacionalidad ✅ con el calendario laboral; documentos, requerimientos, recursos y envíos a Extranjería, fase 2) |

## Fase 0: lo entregado

- Instalación inicial: crea el despacho y la cuenta del titular.
- Acceso: inicio de sesión, recuperación y restablecimiento de contraseña, activación de cuentas invitadas, cambio de contraseña, bloqueo temporal tras 5 intentos fallidos.
- Usuarios: invitación por correo, reenvío, cambio de rol, desactivación y reactivación; el despacho nunca se queda sin titular.
- Roles y permisos editables por despacho (6 roles; el titular siempre tiene todos).
- Listas desplegables parametrizables con los valores del documento (18 listas, 244 nacionalidades).
- Calendario laboral 2026: festivos nacionales, de las 19 comunidades y locales; Alicante precargado.
- Registro de auditoría inalterable.
- Multi-despacho desde el primer día, con aislamiento en la base de datos (Row Level Security).

## Decisiones de interpretación del documento

| Tema | Documento | Decisión | Motivo |
|---|---|---|---|
| Género y sexo | Aparecen los dos campos (págs. 8 y 9) | Un único campo «Género» (Masculino / Femenino) | Es el mismo dato repetido en el borrador |
| Tipo de trámite / procedimiento | La pág. 28 los intercambia respecto a las págs. 31 y 42 | **Trámite** = inicial, renovación, modificación…; **procedimiento** = arraigo, reagrupación… | Lo indican dos de las tres apariciones |
| Contraseña del cliente | Apellido + «1» (pág. 7) | Usuario = DOI; el cliente recibe un enlace para elegir su contraseña | Una contraseña predecible expondría datos personales sensibles |
| Edición de facturas | Número y fecha editables (pág. 42) | Solo en borradores e importaciones; las emitidas se corrigen con factura rectificativa | Normativa Verifactu |
| Avisos de requerimiento | «Cada 5 días antes de la fecha de notificación» (pág. 48) | Aviso cada 5 días hasta contestar + aviso final 2 días hábiles antes del vencimiento (configurable) | Intención: no perder el plazo |
| Plazo de los recursos | Siempre 30 días naturales (pág. 49) | Unidad configurable: días hábiles, naturales o **meses de fecha a fecha** | La reposición y la alzada son de 1 mes y el contencioso de 2 (Ley 39/2015, Ley 29/1998) |
| Reglas de extranjería | Plazos fijos (90/60 días…) | Reglas editables con valores iniciales del Reglamento vigente (RD 1155/2024) | El borrador es de 2024; el Reglamento cambió en 2025 |
| Plazo de renovación | «90 días naturales» tras la caducidad (págs. 20-22) | Se conserva el aviso del borrador (90 días antes; 60 en régimen comunitario) y se añade el plazo legal: desde **2 meses antes** de la caducidad (1 mes en régimen comunitario) hasta **3 meses después**, de fecha a fecha. En Renovaciones, una columna «Estado» (Próxima, Avisar al cliente, En plazo, Caducada: plazo con sanción, Fuera de plazo, Presentada) | RD 1155/2024 arts. 64.1, 71.1, 80.1, 98.4, 177.2 y 178.2; RD 240/2007 art. 11. Los «60/90 días» eran del RD 557/2011, derogado el 20/05/2025 |
| Supuesto de 5 años de nacionalidad | «Refugiado o protección internacional» (pág. 24) | «Refugiado (condición reconocida)» | El art. 22.1 del Código Civil habla solo de quienes «hayan obtenido la condición de refugiado» |
| Renovación de inversores | Aviso de 90 días (pág. 21) | Sin fecha de inicio (se presenta mientras esté vigente) y hasta **90 días hábiles** después de la caducidad | Ley 14/2013 art. 76.3 («noventa días posteriores»); los días sin más son hábiles (art. 30.2 Ley 39/2015) |
| Renovación de protección internacional y «Otros» | Aviso de 90 días (pág. 21) | Protección internacional: sin plazo posterior, el límite es la caducidad (prudencia). «Otros» y los regímenes que añada el despacho usan los valores del RD 1155/2024. Todo editable | La Ley 12/2009 no fija un plazo como el del RD 1155/2024 |
| Fecha de la nacionalidad | Se calcula desde la residencia inicial (pág. 26) | De fecha a fecha, sin moverla a día hábil (es el primer día posible, no un plazo que vence); aviso 3 meses antes, editable | Código Civil arts. 5.1 y 22.3 |
| Calendario de años futuros | — | Si el último día cae en un año sin calendario oficial (2027 es provisional), la fecha se marca y se recalcula al cargar los festivos | Los festivos se publican en el BOE cada otoño |
| Registro de jornada | Solo citado como objetivo (pág. 1) | Fichaje con pausas, correcciones trazadas e informe mensual (fase 8) | Lo exige el art. 34.9 del Estatuto de los Trabajadores |
