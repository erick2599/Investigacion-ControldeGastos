# Ficha de Play Store y Seguridad de los datos

Documento de trabajo para completar Play Console. Todos los textos están en
español y listos para copiar. La información debe coincidir con el
comportamiento real de la app y con la política de privacidad publicada.

## 1. Datos generales

| Campo | Valor |
| --- | --- |
| Nombre de la app | ControlDeGastos |
| Nombre alternativo si ya existe | ControlDeGastos: Finanzas |
| Package | `com.erick2599.controldegastos` |
| Versión | 1.4 (`versionCode` 6) |
| Categoría | Finanzas |
| Etiquetas sugeridas | Finanzas, Presupuesto, Finanzas personales |
| Idioma predeterminado | Español (Latinoamérica) |
| Correo de contacto | `erick2599@gmail.com` |
| Sitio web | https://controldegastosapp-3d716.web.app |
| Política de privacidad | https://controldegastosapp-3d716.web.app/privacidad |
| Eliminación de cuenta | https://controldegastosapp-3d716.web.app/eliminar-cuenta |
| Precio | Gratis |
| Anuncios | No |
| Compras integradas | No |

## 2. Textos de la ficha

### Nombre (máximo 30 caracteres)

```text
ControlDeGastos
```

Alternativa si el nombre no está disponible:

```text
ControlDeGastos: Finanzas
```

### Descripción breve (máximo 80 caracteres)

```text
Controla tus gastos e ingresos, presupuesto mensual e informes en PDF.
```

Tiene 70 caracteres.

### Descripción completa (máximo 4.000 caracteres)

```text
ControlDeGastos es tu aplicación para organizar tus finanzas personales de forma sencilla. Registra tus gastos e ingresos, define un presupuesto mensual y descubre en qué se va tu dinero, sin anuncios y sin conectar tus cuentas bancarias.

QUÉ PUEDES HACER
• Registra gastos e ingresos con concepto, monto, categoría y fecha.
• Clasifica tus movimientos como fijos o variables.
• Configura gastos e ingresos recurrentes que se generan automáticamente cada mes.
• Define tu presupuesto mensual manualmente, a partir de tus ingresos fijos o del promedio de tus últimos meses.
• Consulta cuánto te queda disponible este mes y tu balance histórico.
• Recibe avisos dentro de la app cuando alcances el 80 % de tu presupuesto o lo superes.
• Adjunta fotos de tus recibos a cada gasto.
• Visualiza informes por categoría con gráficas claras.
• Genera reportes en PDF y compártelos por correo o con otras aplicaciones.

TU INFORMACIÓN, SEGURA
• Tus datos se sincronizan con tu cuenta para que no los pierdas al cambiar de dispositivo.
• Cada cuenta solo puede acceder a sus propios movimientos y recibos.
• Las comunicaciones viajan cifradas.
• No mostramos publicidad, no vendemos tus datos y no usamos herramientas de seguimiento publicitario.
• Puedes eliminar tu cuenta y todos tus datos desde Cuenta → Eliminar cuenta.

PARA QUIÉN ES
Ideal para quienes quieren llevar un control diario de sus gastos, organizar un presupuesto mensual, apartar dinero para sus gastos fijos y entender mejor sus hábitos de consumo.

ControlDeGastos no es un banco ni un servicio financiero. No solicita acceso a tus cuentas bancarias ni realiza movimientos de dinero. Toda la información la ingresas tú.

PRIVACIDAD
Política de privacidad: https://controldegastosapp-3d716.web.app/privacidad
Eliminar tu cuenta: https://controldegastosapp-3d716.web.app/eliminar-cuenta

¿Dudas o sugerencias? Escríbenos a erick2599@gmail.com.
```

### Novedades de la versión 1.4 (máximo 500 caracteres)

```text
Primera versión de prueba. Incluye registro de gastos e ingresos, movimientos fijos y recurrentes, presupuesto mensual con avisos al 80 % y 100 %, informes con gráficas, reportes en PDF, sincronización con Firebase y eliminación de cuenta desde la app. Tus datos están protegidos y solo tú puedes acceder a ellos.
```

## 3. Recursos gráficos

| Recurso | Especificación | Archivo |
| --- | --- | --- |
| Icono de la app | 512×512 px, PNG de 32 bits, máximo 1 MB | `store-assets/icono-play-512.png` |
| Gráfico destacado | 1024×500 px, PNG/JPEG, sin transparencia | `store-assets/grafico-destacado-1024x500.png` |
| Capturas de teléfono | Mínimo 2, máximo 8; entre 320 y 3840 px; proporción entre 16:9 y 9:16 | Pendiente de tomar en el dispositivo |
| Capturas de tablet | 2–8; se recomiendan 7" y 10" | Pendiente de tomar en la tablet |

Los recursos se regeneran con:

```powershell
powershell -ExecutionPolicy Bypass -File store-assets/generate-assets.ps1
```

### Capturas recomendadas

Tomar las capturas con datos de demostración, sin nombres, correos ni montos
reales. Se recomienda este orden:

1. **Inicio:** tarjeta «Disponible este mes», «Balance histórico» y lista de movimientos.
2. **Gastos fijos y variables:** insignias y movimientos recurrentes.
3. **Presupuesto:** uso, adherencia y aviso al 80 % o 100 %.
4. **Informes:** gráficas por categoría y balance.
5. **Nuevo gasto:** formulario con categoría, fecha y recibo adjunto.
6. **Cuenta:** menú con «Política de privacidad» y «Eliminar cuenta».

No incluir texto engañoso, premios, descuentos ni botones falsos. Evitar datos
personales reales y capturas con notificaciones del sistema.

## 4. Seguridad de los datos

### Respuestas generales

| Pregunta | Respuesta |
| --- | --- |
| ¿La app recopila o comparte datos del usuario? | Sí |
| ¿Todos los datos se cifran en tránsito? | Sí |
| ¿Se ofrece un mecanismo para solicitar la eliminación? | Sí |
| URL de eliminación de datos | https://controldegastosapp-3d716.web.app/eliminar-cuenta |
| ¿Se comparten datos con terceros? | No |
| ¿Se procesan datos de forma efímera? | No; se almacenan hasta que el usuario elimina su cuenta |
| ¿La app contiene anuncios? | No |
| ¿Usa identificador de publicidad? | No |
| ¿Usa analítica, Crashlytics o seguimiento? | No |
| ¿Tiene revisión independiente de seguridad? | No |
| ¿Cumple la política de Familias? | No aplica; la app no está dirigida a menores |

Firebase actúa como proveedor de infraestructura y encargado del tratamiento,
no como un tercero que recibe datos para fines propios. Por eso no se declara
«datos compartidos».

### Tipos de datos que se deben declarar

| Categoría | Tipo | ¿Se recopila? | ¿Se comparte? | ¿Obligatorio? | Finalidad | ¿Se puede eliminar? |
| --- | --- | --- | --- | --- | --- | --- |
| Información personal | Nombre | Sí | No | Sí | Gestión de la cuenta; funcionalidad de la app | Sí |
| Información personal | Dirección de correo electrónico | Sí | No | Sí | Gestión de la cuenta | Sí |
| Información personal | Identificadores de usuario | Sí | No | Sí | Gestión de la cuenta; funcionalidad de la app | Sí |
| Información financiera | Otra información financiera | Sí | No | No | Funcionalidad de la app | Sí |
| Fotos y videos | Fotos | Sí | No | No | Funcionalidad de la app | Sí |

Detalle:

- **Nombre y apellido:** se piden al registrarse y se usan para personalizar la app.
- **Correo electrónico:** identifica la cuenta y se usa para iniciar sesión y verificar el correo.
- **Identificador de usuario:** UID generado por Firebase Authentication para aislar los datos de cada cuenta.
- **Otra información financiera:** gastos, ingresos, montos, categorías, fechas, notas y presupuesto. El usuario los introduce voluntariamente.
- **Fotos:** imágenes de recibos que el usuario decide adjuntar. Se guardan en Cloud Storage.

### Datos que NO se declaran

No se declaran porque la app no los recopila:

- Ubicación aproximada o precisa.
- Contactos, calendario, mensajes, llamadas o correo.
- Audio, salud, actividad física o datos de navegación.
- Historial de búsquedas o interacciones dentro de la app.
- Registros de fallos, diagnósticos o rendimiento.
- Identificadores de dispositivo o publicidad.

La app solo usa Firebase Authentication, Cloud Firestore y Cloud Storage. No
incluye Analytics, Crashlytics, Performance, Remote Config, FCM ni SDK de
publicidad.

## 5. Clasificación de contenido

Categoría: **Finanzas**. Completar el cuestionario de IARC con estas respuestas:

| Pregunta | Respuesta |
| --- | --- |
| Violencia, sangre o contenido violento | No |
| Contenido sexual, desnudos o insinuaciones | No |
| Lenguaje obsceno o vulgar | No |
| Drogas, alcohol o tabaco | No |
| Juegos de azar, apuestas o casino | No |
| Terror o contenido perturbador | No |
| Interacción entre usuarios, chat o contenido público | No |
| Compartir ubicación con otros usuarios | No |
| Compras digitales o suscripciones | No |
| Anuncios | No |
| Contenido generado por usuarios visible para otros | No |
| Enlaces a sitios externos | No dentro de la app; solo el navegador si el usuario abre la política |

Resultado esperado: **Todos / PEGI 3 / IARC 3+**. La calificación final la
emite IARC después de revisar el cuestionario.

> La app permite exportar un PDF y compartirlo mediante las aplicaciones que
> el usuario elija. Es una acción iniciada por el usuario, no una función
> social ni una publicación dentro de la app.

## 6. Público objetivo

Recomendación: **18 años o más**.

- La app trata información financiera personal y no está diseñada para menores.
- No tiene funciones sociales, chat ni contenido generado visible para otros.
- No se acoge a la política de Familias.

Alternativa: **13 años o más** si se quiere ampliar el público. En ese caso,
mantener las mismas respuestas de contenido y no seleccionar grupos de 12 años
o menos. La opción recomendada sigue siendo 18+ para evitar el tratamiento de
datos financieros de menores.

Preguntas relacionadas:

| Pregunta | Respuesta |
| --- | --- |
| ¿La app está diseñada para niños? | No |
| ¿Puede atraer a niños? | No |
| ¿Incluye funciones para familias? | No |

## 7. Acceso para revisión

La app requiere cuenta. En Play Console, en **Acceso a la app**, seleccionar
«Todas o algunas funciones están restringidas» y pegar:

```text
ControlDeGastos requiere iniciar sesión para acceder a todas las funciones.

Puedes usar la cuenta de revisión:
Correo: [CORREO_DE_REVISION]
Contraseña: [CONTRASEÑA_DE_REVISION]

La cuenta tiene el correo verificado y datos de ejemplo. También puedes crear
una cuenta nueva desde «Registrarme»; después de registrarte, abre el enlace
de verificación que llega al correo y vuelve a la app.
```

**Pendiente antes de enviar:** crear la cuenta de revisión. Se recomienda usar
un alias de Gmail, por ejemplo `erick2599+play@gmail.com`, registrarlo desde
la app, verificar el correo y añadir algunos gastos e ingresos de ejemplo. No
usar una cuenta personal con datos reales.

## 8. Otras declaraciones de Play Console

| Sección | Respuesta |
| --- | --- |
| Anuncios | No contiene anuncios |
| Identificador de publicidad | No usa identificador de publicidad |
| Compras integradas | No |
| Noticias | No es una app de noticias |
| Gobierno | No es una app gubernamental |
| Salud | No es una app de salud |
| Servicios financieros regulados | No; es un registro personal de gastos, no un banco, préstamo, inversión ni criptoactivo |
| App para familias | No |
| COVID-19 | No |
| Teléfono de contacto | Opcional; se puede dejar vacío |
| Sitio web | https://controldegastosapp-3d716.web.app |

## 9. Lista de comprobación antes de enviar

- [ ] Cuenta de desarrollador verificada por Google.
- [ ] Política de privacidad y página de eliminación publicadas y accesibles.
- [ ] Descripción breve y completa cargadas.
- [ ] Icono 512×512 y gráfico 1024×500 cargados.
- [ ] Al menos 2 capturas de teléfono y capturas de tablet si se ofrecen.
- [ ] Seguridad de los datos completada con la tabla de la sección 4.
- [ ] Clasificación de contenido completada.
- [ ] Público objetivo definido (18+ recomendado).
- [ ] Declaración de anuncios e identificador de publicidad.
- [ ] Acceso para revisión con una cuenta verificada y datos de ejemplo.
- [ ] AAB firmado generado con `bundleRelease`.
- [ ] Play App Signing activado en la primera subida.
- [ ] SHA-1 de Play App Signing registrado en Firebase y Google Sign-In probado.
- [ ] Prueba interna con la versión 1.4.
- [ ] Prueba cerrada con 12 testers durante 14 días, si Google la exige.
- [ ] Revisión final de la ficha y envío a producción.

## 10. Artefactos generados

| Artefacto | Ruta | SHA-256 |
| --- | --- | --- |
| AAB firmado 1.4 | `app/build/outputs/bundle/release/app-release.aab` | `845C469E821D620732CC41201222A0DA52B05B015280FB0E58EF7A698E496612` |
| Copia del AAB | `C:\Users\Krissia\Desktop\PlayStore-ControlDeGastos\ControlDeGastos-1.4-release.aab` | Igual que el anterior |
| Icono 512 | `store-assets/icono-play-512.png` | — |
| Gráfico 1024×500 | `store-assets/grafico-destacado-1024x500.png` | — |

El AAB está firmado con la clave release local y **no se ha subido** a Play
Console. Se debe subir cuando la cuenta de desarrollador esté verificada,
preferiblemente a **prueba interna** primero.
